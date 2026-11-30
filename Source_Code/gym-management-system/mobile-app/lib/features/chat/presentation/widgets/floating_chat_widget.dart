import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../../../app/app.dart';
import '../../../auth/presentation/providers/auth_provider.dart';
import '../pages/chat_page.dart';

class FloatingChatWidget extends ConsumerStatefulWidget {
  const FloatingChatWidget({super.key});

  @override
  ConsumerState<FloatingChatWidget> createState() => _FloatingChatWidgetState();
}

class _FloatingChatWidgetState extends ConsumerState<FloatingChatWidget> {
  bool _showBubble = true;

  void _openChatModal() {
    if (globalNavigatorKey.currentContext == null) return;
    showModalBottomSheet(
      context: globalNavigatorKey.currentContext!,
      isScrollControlled: true,
      useSafeArea: true,
      backgroundColor: Colors.transparent,
      builder: (ctx) => Padding(
        padding: EdgeInsets.only(
          top: MediaQuery.of(ctx).padding.top + 20,
        ),
        child: const ClipRRect(
          borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
          child: ChatPage(),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final user = ref.watch(authProvider).value?.session?.user;
    final isLoggedIn = user != null;
    final bottomMargin = isLoggedIn ? 85.0 : 25.0;

    return Positioned(
      right: 18,
      bottom: bottomMargin,
      child: Material(
        color: Colors.transparent,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            // Pop-up bong bóng mời tư vấn giá
            if (_showBubble)
              GestureDetector(
                onTap: _openChatModal,
                child: Container(
                  margin: const EdgeInsets.only(bottom: 8),
                  padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                  decoration: BoxDecoration(
                    gradient: const LinearGradient(
                      colors: [Color(0xFF0878FF), Color(0xFF0056C6)],
                      begin: Alignment.topLeft,
                      end: Alignment.bottomRight,
                    ),
                    borderRadius: const BorderRadius.only(
                      topLeft: Radius.circular(16),
                      topRight: Radius.circular(16),
                      bottomLeft: Radius.circular(16),
                      bottomRight: Radius.circular(4),
                    ),
                    boxShadow: [
                      BoxShadow(
                        color: const Color(0xFF0878FF).withOpacity(0.35),
                        blurRadius: 10,
                        offset: const Offset(0, 4),
                      ),
                    ],
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      const Text(
                        '💬 Tư vấn giá & gói tập ngay!',
                        style: TextStyle(
                          color: Colors.white,
                          fontSize: 12.5,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                      const SizedBox(width: 6),
                      GestureDetector(
                        onTap: () {
                          setState(() {
                            _showBubble = false;
                          });
                        },
                        child: const Icon(
                          Icons.close,
                          size: 14,
                          color: Colors.white70,
                        ),
                      ),
                    ],
                  ),
                ),
              ),

            // Nút tròn Chatbot
            InkWell(
              borderRadius: BorderRadius.circular(35),
              onTap: _openChatModal,
              child: Container(
                width: 58,
                height: 58,
                decoration: BoxDecoration(
                  color: Colors.white,
                  shape: BoxShape.circle,
                  boxShadow: [
                    BoxShadow(
                      color: Colors.black.withOpacity(0.18),
                      blurRadius: 10,
                      offset: const Offset(0, 4),
                    ),
                  ],
                  border: Border.all(color: const Color(0xFF0878FF), width: 2.2),
                ),
                child: const Center(
                  child: Text(
                    '🤖',
                    style: TextStyle(fontSize: 30),
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
