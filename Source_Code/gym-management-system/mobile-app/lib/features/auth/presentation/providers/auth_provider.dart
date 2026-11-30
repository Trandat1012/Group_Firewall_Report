import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../../data/auth_remote_data_source.dart';
import '../../data/auth_repository.dart';
import '../../data/auth_token_storage.dart';
import '../../domain/auth_session.dart';

class AuthState {
  const AuthState({this.session, this.isSubmitting = false, this.errorMessage});

  final AuthSession? session;
  final bool isSubmitting;
  final String? errorMessage;

  bool get isAuthenticated => session != null;
  bool get mustChangePassword => session?.mustChangePassword ?? false;

  AuthState copyWith({
    AuthSession? session,
    bool? isSubmitting,
    String? errorMessage,
    bool clearError = false,
  }) => AuthState(
    session: session ?? this.session,
    isSubmitting: isSubmitting ?? this.isSubmitting,
    errorMessage: clearError ? null : errorMessage ?? this.errorMessage,
  );
}

final secureStorageProvider = Provider<FlutterSecureStorage>(
  (_) => const FlutterSecureStorage(aOptions: AndroidOptions()),
);

final authTokenStorageProvider = Provider<AuthTokenStorage>(
  (ref) => AuthTokenStorage(ref.watch(secureStorageProvider)),
);

final authRemoteDataSourceProvider = Provider<AuthRemoteDataSource>(
  (ref) => AuthRemoteDataSource(ref.watch(authTokenStorageProvider)),
);

final authRepositoryProvider = Provider<AuthRepository>(
  (ref) => AuthRepository(
    ref.watch(authRemoteDataSourceProvider),
    ref.watch(authTokenStorageProvider),
  ),
);

final authProvider = AsyncNotifierProvider<AuthController, AuthState>(
  AuthController.new,
);

class AuthController extends AsyncNotifier<AuthState> {
  late final AuthRepository _repository;

  @override
  Future<AuthState> build() async {
    _repository = ref.watch(authRepositoryProvider);
    final remote = ref.watch(authRemoteDataSourceProvider);
    final subscription = remote.sessionExpired.listen((_) {
      state = const AsyncData(AuthState());
    });
    ref.onDispose(subscription.cancel);
    return AuthState(session: await _repository.restoreSession());
  }

  Future<bool> login(String phone, String password) async {
    final current = state.value ?? const AuthState();
    state = AsyncData(current.copyWith(isSubmitting: true, clearError: true));
    try {
      final session = await _repository.login(phone, password);
      state = AsyncData(AuthState(session: session));
      return true;
    } catch (error) {
      state = AsyncData(AuthState(errorMessage: _friendlyMessage(error)));
      return false;
    }
  }

  Future<bool> changePassword({
    required String newPassword,
    required String confirmPassword,
  }) async {
    final current = state.value;
    if (current?.session == null) return false;
    state = AsyncData(current!.copyWith(isSubmitting: true, clearError: true));
    try {
      await _repository.changePassword(
        newPassword: newPassword,
        confirmPassword: confirmPassword,
      );
      state = AsyncData(
        AuthState(
          session: current.session!.copyWith(mustChangePassword: false),
        ),
      );
      return true;
    } catch (error) {
      state = AsyncData(
        current.copyWith(
          isSubmitting: false,
          errorMessage: _friendlyMessage(error),
        ),
      );
      return false;
    }
  }

  Future<void> logout() async {
    await _repository.logout();
    state = const AsyncData(AuthState());
  }

  String _friendlyMessage(Object error) {
    if (error is DioException) {
      final data = error.response?.data;
      if (data is Map && data['message'] is String) {
        return data['message'] as String;
      }
      if (data is String && data.trim().isNotEmpty) {
        return data;
      }
      if (error.type == DioExceptionType.connectionError ||
          error.type == DioExceptionType.connectionTimeout) {
        return 'Không thể kết nối máy chủ. Vui lòng thử lại.';
      }
      if (error.response?.statusCode == 401) {
        return 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.';
      }
      if (error.response?.statusCode == 400) {
        return 'Thông tin đổi mật khẩu không hợp lệ.';
      }
    }
    return 'Đã có lỗi xảy ra. Vui lòng thử lại.';
  }
}
