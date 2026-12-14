import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';

import '../../features/auth/session.dart';

typedef Json = Map<String, dynamic>;

class ApiClient extends ChangeNotifier {
  ApiClient(Uri base, this._store, {HttpClientAdapter? adapter})
    : _http = Dio(_options(base)),
      _public = Dio(_options(base)) {
    if (adapter != null) {
      _http.httpClientAdapter = adapter;
      _public.httpClientAdapter = adapter;
    }
    _http.interceptors.add(
      InterceptorsWrapper(onRequest: _authorize, onError: _retryUnauthorized),
    );
  }

  static BaseOptions _options(Uri base) => BaseOptions(
    baseUrl: base.toString(),
    connectTimeout: const Duration(seconds: 8),
    receiveTimeout: const Duration(seconds: 25),
    sendTimeout: const Duration(seconds: 30),
    followRedirects: false,
  );

  final SessionStore _store;
  final Dio _http;
  final Dio _public;
  Session? _session;
  Future<void>? _refreshing;
  Future<void> _lastWrite = Future.value();
  int _generation = 0;
  Session? get session => _session;

  @override
  void dispose() {
    _generation++;
    _http.close(force: true);
    _public.close(force: true);
    super.dispose();
  }

  Future<void> restore() async {
    _session = await _store.read();
    if (_session == null) return;
    try {
      final profile = await object('profile/me');
      final current = _session;
      if (current != null && profile['role'] != current.role.code) {
        final role = Role.values.singleWhere(
          (role) => role.code == profile['role'],
        );
        await _save(
          Session(
            current.accessToken,
            current.refreshToken,
            current.username,
            role,
          ),
          _generation,
        );
      }
    } on DioException {
      // The interceptor clears rejected sessions. Offline sessions can retry.
    }
    notifyListeners();
  }

  Future<void> login(String username, String password) async {
    final generation = ++_generation;
    final response = await _public.post<Json>(
      'auth/login',
      data: {'username': username, 'password': password},
    );
    await _save(Session.fromJson(response.data!), generation);
  }

  Future<void> publicPost(String path, Json data) async {
    await _public.post<void>(path, data: data);
  }

  Future<void> logout() async {
    final generation = ++_generation;
    _session = null;
    _refreshing = null;
    notifyListeners();
    await _save(null, generation);
  }

  Future<void> _save(Session? next, int generation) {
    final write = _lastWrite.catchError((Object _) {}).then((_) async {
      if (_generation != generation) return;
      await _store.write(next);
      if (_generation != generation) return;
      _session = next;
      notifyListeners();
    });
    _lastWrite = write;
    return write;
  }

  void _authorize(RequestOptions options, RequestInterceptorHandler handler) {
    options.extra['sessionGeneration'] ??= _generation;
    final token = _session?.accessToken;
    if (options.extra['sessionGeneration'] != _generation || token == null) {
      handler.reject(
        DioException(requestOptions: options, error: 'Session terminée'),
      );
      return;
    }
    options.headers['Authorization'] = 'Bearer $token';
    handler.next(options);
  }

  Future<void> _retryUnauthorized(
    DioException error,
    ErrorInterceptorHandler handler,
  ) async {
    final request = error.requestOptions;
    final session = _session;
    final generation = _generation;
    if (error.response?.statusCode != 401 ||
        request.extra['retried'] == true ||
        request.extra['sessionGeneration'] != generation ||
        session == null) {
      handler.next(error);
      return;
    }

    try {
      if (request.headers['Authorization'] == 'Bearer ${session.accessToken}') {
        final refresh = _refreshing ??= _refresh(session, generation);
        try {
          await refresh;
        } finally {
          if (identical(_refreshing, refresh)) _refreshing = null;
        }
      }
      if (_session == null || _generation != generation) {
        handler.next(error);
        return;
      }
      request.extra['retried'] = true;
      if (request.data case final FormData form) {
        request.data = form.clone();
      }
      handler.resolve(await _http.fetch<dynamic>(request));
    } on DioException catch (failure) {
      handler.next(failure);
    } catch (failure) {
      handler.next(DioException(requestOptions: request, error: failure));
    }
  }

  Future<void> _refresh(Session session, int generation) async {
    try {
      final result = await _public.post<Json>(
        'auth/refresh',
        data: {'refreshToken': session.refreshToken},
      );
      await _save(Session.fromJson(result.data!), generation);
    } on DioException catch (error) {
      if (_generation == generation &&
          const {400, 401, 403}.contains(error.response?.statusCode)) {
        await logout();
      }
      rethrow;
    }
  }

  Future<Json> object(String path, {Json? query}) async =>
      (await _http.get<Json>(path, queryParameters: query)).data!;

  Future<List<Json>> list(String path, {Json? query}) async =>
      (await _http.get<List<dynamic>>(
        path,
        queryParameters: query,
      )).data!.cast<Json>();

  Future<dynamic> get(String path, {Json? query}) async =>
      (await _http.get<dynamic>(path, queryParameters: query)).data;

  Future<dynamic> send(
    String method,
    String path, {
    Object? data,
    Json? query,
    Duration? receiveTimeout,
  }) async => (await _http.request<dynamic>(
    path,
    data: data,
    queryParameters: query,
    options: Options(method: method, receiveTimeout: receiveTimeout),
  )).data;

  Future<Response<List<int>>> download(String path, {Json? query}) =>
      _http.get<List<int>>(
        path,
        queryParameters: query,
        options: Options(responseType: ResponseType.bytes),
      );

  Future<ResponseBody> events(CancelToken cancel) async =>
      (await _http.get<ResponseBody>(
        'notifications/stream',
        cancelToken: cancel,
        options: Options(
          responseType: ResponseType.stream,
          receiveTimeout: Duration.zero,
          headers: {'Accept': 'text/event-stream'},
        ),
      )).data!;
}

final _internalReference = RegExp(
  r'\b(?:id|uuid|identifiant interne)\s*[:=]?\s*(?:[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}|\d+)\b'
  r'|\b[a-z][a-z_]*id["\x27]?\s*[:=]\s*["\x27]?\d+\b|#\d+\b',
  caseSensitive: false,
);
final _databaseError = RegExp(
  r'could not execute statement|SQL(?:State|Exception|GrammarException)|JDBC exception|constraint \[|\[insert into |\[update ',
  caseSensitive: false,
);

String visibleServerMessage(String message, {required bool showInternalIds}) {
  if (showInternalIds) return message;
  if (_databaseError.hasMatch(message))
    return 'Impossible de traiter ces données.';
  return message.replaceAll(_internalReference, '—');
}

String errorMessage(Object error, {bool showInternalIds = false}) {
  if (error is FormatException) return error.message;
  if (error is DioException) {
    if (error.type == DioExceptionType.connectionError ||
        error.type == DioExceptionType.connectionTimeout ||
        (error.type == DioExceptionType.unknown && error.response == null)) {
      return 'Connexion au serveur impossible. Vérifiez le Wi-Fi, '
          'l’adresse du serveur et le pare-feu.';
    }
    if (error.type == DioExceptionType.receiveTimeout ||
        error.type == DioExceptionType.sendTimeout) {
      return 'Le serveur a mis trop de temps à répondre. Réessayez.';
    }
    if (!showInternalIds && error.response?.statusCode == 404) {
      return 'La ressource est introuvable.';
    }
    final body = error.response?.data;
    if (body is Map) {
      if (body['errors'] case final Map<dynamic, dynamic> fields) {
        final messages = fields.values.whereType<String>().toSet();
        if (messages.isNotEmpty) {
          return visibleServerMessage(
            messages.join('\n'),
            showInternalIds: showInternalIds,
          );
        }
      }
      if (body['message'] case final String message) {
        return visibleServerMessage(message, showInternalIds: showInternalIds);
      }
    }
    return switch (error.response?.statusCode) {
      401 => 'Identifiants invalides ou session expirée.',
      403 => 'Vous n’avez pas accès à cette opération.',
      404 => 'La ressource est introuvable.',
      final int status when status >= 500 =>
        'Le serveur ne peut pas traiter la demande.',
      _ => 'La demande a échoué. Réessayez.',
    };
  }
  return 'La demande a échoué. Réessayez.';
}
