import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../domain/auth_session.dart';
import '../domain/auth_user.dart';

class AuthTokenStorage {
  AuthTokenStorage(this._storage);

  static const accessTokenKey = 'auth_access_token';
  static const refreshTokenKey = 'auth_refresh_token';
  static const userKey = 'auth_user';
  static const mustChangePasswordKey = 'auth_must_change_password';

  final FlutterSecureStorage _storage;
  bool _initialized = false;
  String? _accessToken;
  String? _refreshToken;
  AuthUser? _user;
  bool _mustChangePassword = false;

  Future<void> save(AuthSession session) async {
    _initialized = true;
    _accessToken = session.accessToken;
    _refreshToken = session.refreshToken;
    _user = session.user;
    _mustChangePassword = session.mustChangePassword;
    await Future.wait([
      _storage.write(key: accessTokenKey, value: session.accessToken),
      _storage.write(key: refreshTokenKey, value: session.refreshToken),
      _storage.write(key: userKey, value: jsonEncode(session.user.toJson())),
      _storage.write(
        key: mustChangePasswordKey,
        value: session.mustChangePassword.toString(),
      ),
    ]);
  }

  Future<AuthSession?> read() async {
    if (_initialized) return _cachedSession();
    final values = await Future.wait([
      _storage.read(key: accessTokenKey),
      _storage.read(key: refreshTokenKey),
      _storage.read(key: userKey),
      _storage.read(key: mustChangePasswordKey),
    ]);
    _initialized = true;
    final accessToken = values[0];
    final refreshToken = values[1];
    final userJson = values[2];
    if (accessToken == null || refreshToken == null || userJson == null) {
      return null;
    }
    _accessToken = accessToken;
    _refreshToken = refreshToken;
    _user = AuthUser.fromJson(jsonDecode(userJson) as Map<String, dynamic>);
    _mustChangePassword = values[3] == 'true';
    return _cachedSession();
  }

  Future<String?> readAccessToken() async {
    if (!_initialized) await read();
    return _accessToken;
  }

  Future<String?> readRefreshToken() async {
    if (!_initialized) await read();
    return _refreshToken;
  }

  Future<void> updateTokens(String accessToken, String refreshToken) async {
    _initialized = true;
    _accessToken = accessToken;
    _refreshToken = refreshToken;
    await Future.wait([
      _storage.write(key: accessTokenKey, value: accessToken),
      _storage.write(key: refreshTokenKey, value: refreshToken),
    ]);
  }

  Future<void> markPasswordChanged() {
    _mustChangePassword = false;
    return _storage.write(key: mustChangePasswordKey, value: 'false');
  }

  Future<void> clear() async {
    _initialized = true;
    _accessToken = null;
    _refreshToken = null;
    _user = null;
    _mustChangePassword = false;
    await Future.wait([
      _storage.delete(key: accessTokenKey),
      _storage.delete(key: refreshTokenKey),
      _storage.delete(key: userKey),
      _storage.delete(key: mustChangePasswordKey),
    ]);
  }

  AuthSession? _cachedSession() {
    if (_accessToken == null || _refreshToken == null || _user == null) {
      return null;
    }
    return AuthSession(
      accessToken: _accessToken!,
      refreshToken: _refreshToken!,
      mustChangePassword: _mustChangePassword,
      user: _user!,
    );
  }
}
