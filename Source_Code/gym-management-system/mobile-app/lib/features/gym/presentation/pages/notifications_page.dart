import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../domain/gym_models.dart';
import '../providers/gym_providers.dart';
import '../widgets/gym_widgets.dart';

class NotificationsPage extends ConsumerWidget {
  const NotificationsPage({super.key});
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final notifications = ref.watch(notificationsProvider);
    return Scaffold(
      backgroundColor: const Color(0xFFF7F8FC),
      appBar: AppBar(
        title: const Text('Thông báo'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
        actions: [
          IconButton.filledTonal(
            tooltip: 'Đánh dấu tất cả đã đọc',
            onPressed: notifications.value?.any((item) => !item.read) == true
                ? () async {
                    try {
                      await ref
                          .read(gymRepositoryProvider)
                          .markAllNotificationsRead();
                      ref.invalidate(notificationsProvider);
                      if (context.mounted) {
                        showMessage(
                          context,
                          'Đã đánh dấu tất cả thông báo là đã đọc',
                        );
                      }
                    } catch (error) {
                      if (context.mounted) {
                        showMessage(context, friendlyError(error), error: true);
                      }
                    }
                  }
                : null,
            icon: const Icon(Icons.done_all_rounded),
          ),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: () => ref.refresh(notificationsProvider.future),
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(14, 14, 14, 100),
          children: [
            notifications.when(
              loading: () =>
                  const SizedBox(height: 300, child: LoadingOrError()),
              error: (error, _) => SizedBox(
                height: 300,
                child: LoadingOrError(
                  error: error,
                  onRetry: () => ref.invalidate(notificationsProvider),
                ),
              ),
              data: (items) => items.isEmpty
                  ? const EmptyState(
                      icon: Icons.notifications_none_rounded,
                      message: 'Bạn chưa có thông báo nào',
                    )
                  : Column(
                      children: items
                          .map((item) => _NotificationTile(item: item))
                          .toList(),
                    ),
            ),
          ],
        ),
      ),
    );
  }
}

class _NotificationTile extends ConsumerWidget {
  const _NotificationTile({required this.item});
  final AppNotification item;
  @override
  Widget build(BuildContext context, WidgetRef ref) => InkWell(
    borderRadius: BorderRadius.circular(13),
    onTap: () async {
      if (!item.read) {
        await ref.read(gymRepositoryProvider).markNotificationRead(item.id);
        ref.invalidate(notificationsProvider);
      }
      if (!context.mounted) return;
      showDialog<void>(
        context: context,
        builder: (_) => AlertDialog(
          title: Text(item.title),
          content: Text(item.content),
          actions: [
            FilledButton(
              onPressed: () => Navigator.pop(context),
              child: const Text('Đã hiểu'),
            ),
          ],
        ),
      );
    },
    child: Container(
      margin: const EdgeInsets.only(bottom: 10),
      padding: const EdgeInsets.all(13),
      decoration: BoxDecoration(
        color: item.read ? Colors.white : const Color(0xFFEEF2FF),
        borderRadius: BorderRadius.circular(13),
        boxShadow: const [BoxShadow(color: Color(0x0A000000), blurRadius: 6)],
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 42,
            height: 42,
            decoration: BoxDecoration(
              color: AppTheme.primary.withValues(alpha: .1),
              borderRadius: BorderRadius.circular(12),
            ),
            child: const Icon(
              Icons.notifications_active_outlined,
              color: AppTheme.primary,
            ),
          ),
          const SizedBox(width: 11),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        item.title,
                        style: const TextStyle(fontWeight: FontWeight.w800),
                      ),
                    ),
                    if (!item.read)
                      const CircleAvatar(
                        radius: 4,
                        backgroundColor: AppTheme.primary,
                      ),
                  ],
                ),
                const SizedBox(height: 5),
                Text(
                  item.content,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    fontSize: 12,
                    color: Color(0xFF5D6475),
                    height: 1.35,
                  ),
                ),
                const SizedBox(height: 6),
                Text(
                  formatDateTime(item.createdAt),
                  style: const TextStyle(
                    fontSize: 10,
                    color: Color(0xFF8D94A5),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    ),
  );
}
