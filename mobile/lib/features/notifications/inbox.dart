import 'dart:async';
import 'dart:convert';

import 'package:dio/dio.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_actions.dart';
import '../../core/widgets/records.dart';

class Inbox extends ChangeNotifier with WidgetsBindingObserver {
  Inbox(this.api) {
    WidgetsBinding.instance.addObserver(this);
    _resume();
  }

  final ApiClient api;
  final changes = ValueNotifier(0);
  CancelToken? _connection;
  Timer? _poll;
  Future<void>? _pendingCount;
  int unread = 0;
  bool _disposed = false;

  void _resume() {
    if (_connection != null || _disposed) return;
    final cancel = CancelToken();
    _connection = cancel;
    unawaited(_connect(cancel));
    _poll = Timer.periodic(
      const Duration(seconds: 60),
      (_) => unawaited(refreshCount()),
    );
    unawaited(refreshCount());
  }

  void _pause() {
    _connection?.cancel();
    _connection = null;
    _poll?.cancel();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _resume();
    } else if (state == AppLifecycleState.paused ||
        state == AppLifecycleState.detached ||
        state == AppLifecycleState.hidden) {
      _pause();
    }
  }

  Future<void> _connect(CancelToken cancel) async {
    var retrySeconds = 2;
    while (!cancel.isCancelled) {
      try {
        final response = await api.events(cancel);
        final lines = response.stream
            .cast<List<int>>()
            .transform(utf8.decoder)
            .transform(const LineSplitter());
        String? event;
        await for (final line in lines) {
          if (cancel.isCancelled || _disposed) return;
          if (line.isEmpty) {
            if (event == 'connected') retrySeconds = 2;
            if (event == 'connected' || event == 'notification') {
              changes.value++;
              unawaited(refreshCount());
            }
            event = null;
          } else if (line.startsWith('event:')) {
            event = line.substring(6).trim();
          }
        }
      } on DioException {
        if (cancel.isCancelled || api.session == null) return;
      } catch (_) {
        if (cancel.isCancelled) return;
      }
      await Future.any([
        Future<void>.delayed(Duration(seconds: retrySeconds)),
        cancel.whenCancel,
      ]);
      retrySeconds = (retrySeconds * 2).clamp(2, 30);
    }
  }

  Future<void> refreshCount() async {
    final pending = _pendingCount ??= _update();
    try {
      await pending;
    } finally {
      if (identical(_pendingCount, pending)) _pendingCount = null;
    }
  }

  Future<void> _update() async {
    try {
      final rows = await api.list('notifications/me');
      if (_disposed) return;
      unread = rows.where((row) => row['isRead'] != true).length;
      notifyListeners();
    } catch (_) {
      // Keep the last known badge during temporary network failures.
    }
  }

  @override
  void dispose() {
    _disposed = true;
    WidgetsBinding.instance.removeObserver(this);
    _pause();
    changes.dispose();
    super.dispose();
  }
}

class NotificationPage extends StatelessWidget {
  const NotificationPage(this.inbox, {super.key});
  final Inbox inbox;

  Command _update(Command command) => Command(command.label, (context) async {
    await command.run(context);
    await inbox.refreshCount();
  }, icon: command.icon);

  @override
  Widget build(BuildContext context) => Records(
    load: () => inbox.api.list('notifications/me'),
    titleOf: (row) =>
        row['isRead'] == true ? 'Notification' : 'Notification non lue',
    subtitleOf: (row) =>
        '${visibleServerMessage(displayValue(row['message']), showInternalIds: RecordViewScope.showsInternalIds(context))}\n'
        '${displayValue(row['createdAt'])}',
    refreshSignal: inbox.changes,
    filters: const {'isRead': 'Lu', 'type': 'Type'},
    commands: [
      _update(
        mutate(
          inbox.api,
          'Tout marquer comme lu',
          'PUT',
          'notifications/read-all',
          confirmation: false,
        ),
      ),
      _update(mutate(inbox.api, 'Effacer tout', 'DELETE', 'notifications/me')),
    ],
    rowCommands: (row) => [
      if (row['isRead'] != true)
        _update(
          mutate(
            inbox.api,
            'Marquer comme lu',
            'PUT',
            'notifications/${row['id']}/read',
            confirmation: false,
          ),
        ),
    ],
  );
}
