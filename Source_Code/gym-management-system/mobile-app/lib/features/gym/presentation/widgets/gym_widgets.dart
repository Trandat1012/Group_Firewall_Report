import 'package:dio/dio.dart';
import 'package:flutter/material.dart';

import '../../../../core/config/app_config.dart';
import '../../../../core/theme/app_theme.dart';
import '../../domain/gym_models.dart';

class SectionTitle extends StatelessWidget {
  const SectionTitle(this.title, {super.key, this.action});
  final String title;
  final Widget? action;
  @override
  Widget build(BuildContext context) => Row(
    children: [
      Expanded(
        child: Text(
          title,
          style: const TextStyle(
            fontSize: 19,
            fontWeight: FontWeight.w800,
            color: Color(0xFF202638),
          ),
        ),
      ),
      ?action,
    ],
  );
}

class EmptyState extends StatelessWidget {
  const EmptyState({super.key, required this.icon, required this.message});
  final IconData icon;
  final String message;
  @override
  Widget build(BuildContext context) => Center(
    child: Padding(
      padding: const EdgeInsets.all(32),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 48, color: const Color(0xFFADB5C7)),
          const SizedBox(height: 12),
          Text(
            message,
            textAlign: TextAlign.center,
            style: const TextStyle(color: Color(0xFF73798B)),
          ),
        ],
      ),
    ),
  );
}

class LoadingOrError extends StatelessWidget {
  const LoadingOrError({super.key, this.error, this.onRetry});
  final Object? error;
  final VoidCallback? onRetry;
  @override
  Widget build(BuildContext context) => Center(
    child: error == null
        ? const CircularProgressIndicator()
        : Padding(
            padding: const EdgeInsets.all(24),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(friendlyError(error!), textAlign: TextAlign.center),
                const SizedBox(height: 12),
                OutlinedButton(
                  onPressed: onRetry,
                  child: const Text('Thử lại'),
                ),
              ],
            ),
          ),
  );
}

class StatusChip extends StatelessWidget {
  const StatusChip(this.status, {super.key});
  final BookingStatus status;
  @override
  Widget build(BuildContext context) {
    final color = switch (status) {
      BookingStatus.confirmed => AppTheme.primary,
      BookingStatus.completed => const Color(0xFF159A63),
      BookingStatus.pending => const Color(0xFFE08A16),
      BookingStatus.rejected ||
      BookingStatus.cancelledByMember ||
      BookingStatus.cancelledByTrainer => const Color(0xFFD74848),
      BookingStatus.expired => const Color(0xFF73798B),
    };
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 5),
      decoration: BoxDecoration(
        color: color.withValues(alpha: .11),
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(
        bookingStatusLabel(status),
        style: TextStyle(
          fontSize: 9,
          fontWeight: FontWeight.w800,
          color: color,
        ),
      ),
    );
  }
}

class AvatarImage extends StatelessWidget {
  const AvatarImage({
    super.key,
    required this.name,
    this.url,
    this.radius = 25,
  });
  final String name;
  final String? url;
  final double radius;
  @override
  Widget build(BuildContext context) {
    final imageUrl = url == null || url!.isEmpty
        ? null
        : url!.startsWith('http')
        ? url!
        : '${AppConfig.apiBaseUrl}${url!.startsWith('/') ? '' : '/'}$url';
    return CircleAvatar(
      radius: radius,
      backgroundColor: const Color(0xFFE3E9FF),
      backgroundImage: imageUrl == null ? null : NetworkImage(imageUrl),
      child: imageUrl == null
          ? Text(
              name.isEmpty ? 'P' : name[0].toUpperCase(),
              style: const TextStyle(
                color: AppTheme.primary,
                fontWeight: FontWeight.w800,
              ),
            )
          : null,
    );
  }
}

String friendlyError(Object error) {
  if (error is DioException) {
    final data = error.response?.data;
    if (data is Map && data['message'] is String) {
      return data['message'] as String;
    }
    if (error.type == DioExceptionType.connectionTimeout ||
        error.type == DioExceptionType.connectionError) {
      return 'Không thể kết nối máy chủ. Vui lòng thử lại.';
    }
  }
  return 'Đã có lỗi xảy ra. Vui lòng thử lại.';
}

void showMessage(BuildContext context, String message, {bool error = false}) {
  ScaffoldMessenger.of(context).showSnackBar(
    SnackBar(
      content: Text(message),
      backgroundColor: error
          ? const Color(0xFFD74848)
          : const Color(0xFF159A63),
    ),
  );
}
