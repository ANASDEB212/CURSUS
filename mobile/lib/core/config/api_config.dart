class ApiConfig {
  static const _configuredUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://10.0.2.2:8080/api',
  );

  static Uri get baseUri => parse(_configuredUrl);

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
        'API_BASE_URL doit se terminer par /api et utiliser HTTPS ou une '
        'adresse IPv4 privée en HTTP.',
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
