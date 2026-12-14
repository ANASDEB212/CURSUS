import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';

enum Role {
  admin('ROLE_ADMIN', 'Administration'),
  head('ROLE_HEAD_OF_DEPARTMENT', 'Chef de département'),
  teacher('ROLE_TEACHER', 'Enseignant'),
  student('ROLE_STUDENT', 'Étudiant');

  const Role(this.code, this.label);
  final String code;
  final String label;
}

class Session {
  const Session(this.accessToken, this.refreshToken, this.username, this.role);

  factory Session.fromJson(Map<String, dynamic> json) => Session(
    json['accessToken'] as String,
    json['refreshToken'] as String,
    json['username'] as String,
    Role.values.singleWhere((role) => role.code == json['role']),
  );

  final String accessToken;
  final String refreshToken;
  final String username;
  final Role role;

  Map<String, String> toJson() => {
    'accessToken': accessToken,
    'refreshToken': refreshToken,
    'username': username,
    'role': role.code,
  };
}

abstract interface class SessionStore {
  Future<Session?> read();
  Future<void> write(Session? session);
}

class SecureSessionStore implements SessionStore {
  const SecureSessionStore(this.origin);
  final String origin;
  static const _storage = FlutterSecureStorage();

  String get _key => 'grade-session:$origin';

  @override
  Future<Session?> read() async {
    final value = await _storage.read(key: _key);
    if (value == null) return null;
    try {
      return Session.fromJson(jsonDecode(value) as Map<String, dynamic>);
    } catch (_) {
      await write(null);
      return null;
    }
  }

  @override
  Future<void> write(Session? session) => session == null
      ? _storage.delete(key: _key)
      : _storage.write(key: _key, value: jsonEncode(session.toJson()));
}
