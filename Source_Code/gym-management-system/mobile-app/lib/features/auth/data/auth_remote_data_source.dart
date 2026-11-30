import 'dart:async';

import 'package:dio/dio.dart';

import '../../../core/config/app_config.dart';
import '../domain/auth_session.dart';
import 'auth_token_storage.dart';

class AuthRemoteDataSource {
  AuthRemoteDataSource(this._storage) {
    _dio.interceptors.add(
      InterceptorsWrapper(
        onRequest: _authorize,
        onError: _refreshOnUnauthorized,
      ),
    );
  }

  final AuthTokenStorage _storage;
  late final Dio _dio = Dio(
    BaseOptions(
      baseUrl: AppConfig.apiBaseUrl,
      connectTimeout: const Duration(seconds: 5),
      sendTimeout: const Duration(seconds: 8),
      receiveTimeout: const Duration(seconds: 10),
      headers: {'Content-Type': 'application/json'},
    ),
  );
  late final Dio _refreshDio = Dio(
    BaseOptions(
      baseUrl: AppConfig.apiBaseUrl,
      connectTimeout: const Duration(seconds: 5),
      sendTimeout: const Duration(seconds: 8),
      receiveTimeout: const Duration(seconds: 10),
    ),
  );
  Completer<String?>? _refreshCompleter;
  final _sessionExpiredController = StreamController<void>.broadcast();

  Stream<void> get sessionExpired => _sessionExpiredController.stream;

  Future<dynamic> get(
    String path, {
    Map<String, dynamic>? queryParameters,
  }) async =>
      (await _dio.get<dynamic>(path, queryParameters: queryParameters)).data;

  Future<dynamic> post(String path, {Object? data, Options? options}) async =>
      (await _dio.post<dynamic>(path, data: data, options: options)).data;
  Future<dynamic> getPublic(
    String path, {
    Map<String, dynamic>? queryParameters,
  }) async => (await _dio.get<dynamic>(
    path,
    queryParameters: queryParameters,
    options: Options(extra: {'skipAuth': true}),
  )).data;


  Future<dynamic> put(String path, {Object? data}) async =>
      (await _dio.put<dynamic>(path, data: data)).data;

  Future<dynamic> patch(String path, {Object? data}) async =>
      (await _dio.patch<dynamic>(path, data: data)).data;

  Future<void> delete(String path) async => _dio.delete<dynamic>(path);

  Future<AuthSession> login(String phone, String password) async {
    final response = await _dio.post<Map<String, dynamic>>(
      '/api/v1/auth/login',
      data: {'phone': phone.trim(), 'password': password},
      options: Options(extra: {'skipAuth': true}),
    );
    return AuthSession.fromJson(response.data!);
  }

  Future<void> forgotPassword(String phone, String email) async {
    await _dio.post<dynamic>(
      '/api/v1/auth/forgot-password',
      data: {'phone': phone.trim(), 'email': email.trim()},
      options: Options(extra: {'skipAuth': true}),
    );
  }

  Future<void> changePassword({
    required String newPassword,
    required String confirmPassword,
  }) async {
    // The API intentionally returns 204 No Content. Using a dynamic response
    // prevents platform-specific Dio transformers from trying to decode an
    // empty response as `void`.
    await _dio.post<dynamic>(
      '/api/v1/auth/change-password',
      data: {'newPassword': newPassword, 'confirmPassword': confirmPassword},
    );
  }

  Future<void> logout(String refreshToken) async {
    await _dio.post<dynamic>(
      '/api/v1/auth/logout',
      data: {'refreshToken': refreshToken},
    );
  }

  Future<void> _authorize(
    RequestOptions options,
    RequestInterceptorHandler handler,
  ) async {
    if (options.extra['skipAuth'] != true) {
      final token = await _storage.readAccessToken();
      if (token != null) options.headers['Authorization'] = 'Bearer $token';
    }
    handler.next(options);
  }

  Future<void> _refreshOnUnauthorized(
    DioException error,
    ErrorInterceptorHandler handler,
  ) async {
    final request = error.requestOptions;
    if (error.response?.statusCode != 401 ||
        request.extra['skipAuth'] == true ||
        request.extra['retried'] == true) {
      handler.next(error);
      return;
    }

    final newToken = await refreshAccessToken();
    if (newToken == null) {
      await _storage.clear();
      _sessionExpiredController.add(null);
      handler.next(error);
      return;
    }

    request.extra['retried'] = true;
    request.headers['Authorization'] = 'Bearer $newToken';
    try {
      handler.resolve(await _dio.fetch<dynamic>(request));
    } on DioException catch (retryError) {
      handler.next(retryError);
    }
  }

  Future<String?> refreshAccessToken() async {
    if (_refreshCompleter != null) return _refreshCompleter!.future;
    final completer = Completer<String?>();
    _refreshCompleter = completer;
    try {
      final refreshToken = await _storage.readRefreshToken();
      if (refreshToken == null) {
        completer.complete(null);
      } else {
        final response = await _refreshDio.post<Map<String, dynamic>>(
          '/api/v1/auth/refresh',
          data: {'refreshToken': refreshToken},
        );
        final data = response.data!;
        final accessToken = data['accessToken'] as String;
        await _storage.updateTokens(
          accessToken,
          data['refreshToken'] as String,
        );
        completer.complete(accessToken);
      }
    } catch (_) {
      completer.complete(null);
    } finally {
      _refreshCompleter = null;
    }
    return completer.future;
  }
}
