import 'auth_user.dart';

class AuthSession {
  const AuthSession({
    required this.accessToken,
    required this.refreshToken,
    required this.mustChangePassword,
    required this.user,
  });

  final String accessToken;
  final String refreshToken;
  final bool mustChangePassword;
  final AuthUser user;

  factory AuthSession.fromJson(Map<String, dynamic> json) => AuthSession(
    accessToken: json['accessToken'] as String,
    refreshToken: json['refreshToken'] as String,
    mustChangePassword: json['mustChangePassword'] as bool,
    user: AuthUser.fromJson(json['user'] as Map<String, dynamic>),
  );

  AuthSession copyWith({
    String? accessToken,
    String? refreshToken,
    bool? mustChangePassword,
  }) => AuthSession(
    accessToken: accessToken ?? this.accessToken,
    refreshToken: refreshToken ?? this.refreshToken,
    mustChangePassword: mustChangePassword ?? this.mustChangePassword,
    user: user,
  );
}
