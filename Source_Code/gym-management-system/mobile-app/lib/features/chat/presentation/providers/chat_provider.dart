import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter/material.dart';
import 'package:dio/dio.dart';
import '../../data/models/chat_message.dart';
import '../../../auth/presentation/providers/auth_provider.dart';
import '../../../../app/app.dart';
import '../../../membership/presentation/pages/membership_packages_page.dart';
import '../../../profile/presentation/pages/workout_history_page.dart';

class ChatState {
  final List<ChatMessage> messages;
  final bool isLoading;
  final String? error;

  ChatState({
    this.messages = const [],
    this.isLoading = false,
    this.error,
  });

  ChatState copyWith({
    List<ChatMessage>? messages,
    bool? isLoading,
    String? error,
  }) {
    return ChatState(
      messages: messages ?? this.messages,
      isLoading: isLoading ?? this.isLoading,
      error: error,
    );
  }
}

class ChatContextNotifier extends Notifier<String> {
  @override
  String build() => 'Trang chủ (Dashboard)';

  void setContext(String context) {
    state = context;
  }
}

final chatContextProvider = NotifierProvider<ChatContextNotifier, String>(() {
  return ChatContextNotifier();
});

class ChatNotifier extends Notifier<ChatState> {
  @override
  ChatState build() {
    return ChatState(
      messages: [
        ChatMessage(
          text: 'Xin chào! Mình là Chuyên viên tư vấn ảo của PulseFit Gym. Mình có thể hỗ trợ tư vấn bảng giá, các gói tập và dịch vụ phòng tập cho bạn hôm nay!',
          isUser: false,
        ),
      ],
    );
  }

  Future<void> sendMessage(String text) async {
    if (text.trim().isEmpty) return;

    // Add user message
    final userMessage = ChatMessage(text: text, isUser: true);
    state = state.copyWith(
      messages: [userMessage, ...state.messages],
      isLoading: true,
      error: null,
    );

    try {
      final dio = ref.read(authRemoteDataSourceProvider);
      
      // Build history. The state.messages is reversed (newest first), so we need to reverse it back for API
      // Also we skip the very first message which is just added, and the initial greeting.
      final historyRaw = state.messages
          .skip(1)
          .take(10)
          .toList()
          .reversed
          .where((m) => !m.text.startsWith('Xin chào!'))
          .toList();
      final history = historyRaw.map((m) => {
        'role': m.isUser ? 'user' : 'model',
        'text': m.text,
      }).toList();

      final auth = ref.read(authProvider).value;
      final isAuthenticated = auth?.isAuthenticated ?? false;

      final responseData = await dio.post(
        '/api/v1/chat',
        data: {
          'message': text.trim(),
          'history': history,
        },
        options: Options(
          receiveTimeout: const Duration(seconds: 60),
          extra: isAuthenticated ? null : {'skipAuth': true},
        ),
      );

      final replyText = responseData['reply'] as String;
      final action = responseData['action'] as String?;
      final targetId = responseData['targetId'] as String?;
      
      final botMessage = ChatMessage(text: replyText, isUser: false);
      
      state = state.copyWith(
        messages: [botMessage, ...state.messages],
        isLoading: false,
      );
      
      // Handle Action Routing
      if (action != null) {
        // Wait a little for UI to update chat message
        await Future.delayed(const Duration(milliseconds: 500));
        _handleActionRoute(action, targetId);
      }
    } on DioException catch (e) {
      String errMsg = 'Lỗi kết nối đến server.';
      if (e.response != null && e.response?.data is Map) {
        errMsg = (e.response?.data['message'] ?? errMsg).toString();
      }
      state = state.copyWith(
        isLoading: false,
        error: errMsg,
      );
    } catch (e) {
      state = state.copyWith(
        isLoading: false,
        error: 'Đã xảy ra lỗi không xác định.',
      );
    }
  }

  void _handleActionRoute(String action, String? targetId) {
    // Đã bỏ toàn bộ hiệu ứng chuyển trang theo yêu cầu của user.
    // Chat window sẽ luôn được giữ nguyên.
  }
}

final chatProvider = NotifierProvider.autoDispose<ChatNotifier, ChatState>(() {
  return ChatNotifier();
});
