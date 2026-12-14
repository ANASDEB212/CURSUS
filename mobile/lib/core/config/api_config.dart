import 'package:flutter_secure_storage/flutter_secure_storage.dart';

class ApiConfig {
  static const configuredUrl = String.fromEnvironment('API_BASE_URL');
  static const _storage = FlutterSecureStorage();
  static const _storageKey = 'grade-api-url';

  static Future<Uri?> load() async {
    final saved = await _storage.read(key: _storageKey);
    final value = saved ?? configuredUrl;
    return value.trim().isEmpty ? null : parse(value);
  }

  static Future<void> save(Uri base) =>
      _storage.write(key: _storageKey, value: base.toString());

  static Uri parseAddress(String value) {
    final address = value.trim();
    if (RegExp(r'^\d{1,3}(\.\d{1,3}){3}(:\d+)?$').hasMatch(address)) {
      final host = address.contains(':') ? address : '$address:8080';
      return parse('http://$host/api');
    }
    return parse(address);
  }

  static Uri parse(String value) {
    final uri = Uri.tryParse(value.trim());
    if (uri == null ||
        !uri.hasAuthority ||
        uri.host.isEmpty ||
        uri.userInfo.isNotEmpty ||
        uri.hasQuery ||
        uri.hasFragment ||
        (uri.path != '/api' && uri.path != '/api/') ||
        uri.port <= 0 ||
        uri.port > 65535 ||
        uri.host.toLowerCase() == 'localhost' ||
        uri.host == '::1' ||
        uri.host == '0.0.0.0' ||
        uri.host.startsWith('127.') ||
        (uri.scheme != 'https' &&
            (uri.scheme != 'http' || !_isPrivateIpv4(uri.host)))) {
      throw const FormatException(
        'Saisissez une IPv4 privée (ex. 192.168.1.100) ou une URL complète '
        'se terminant par /api. Utilisez HTTPS hors du réseau local.',
      );
    }
    return uri.replace(path: '/api/');
  }

  static bool _isPrivateIpv4(String host) {
    final parts = host.split('.').map(int.tryParse).toList();
    if (parts.length != 4 ||
        parts.any((part) => part == null || part < 0 || part > 255)) {
      return false;
    }
    return parts[0] == 10 ||
        (parts[0] == 172 && parts[1]! >= 16 && parts[1]! <= 31) ||
        (parts[0] == 192 && parts[1] == 168);
  }
}
