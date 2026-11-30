import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../app/app.dart';
import '../../gym/presentation/pages/notifications_page.dart';
import '../../gym/presentation/providers/gym_providers.dart';
import '../data/notification_socket_client.dart';

class RealtimeNotificationListener extends ConsumerStatefulWidget {
  const RealtimeNotificationListener({super.key, required this.child});
  final Widget child;

  @override
  ConsumerState<RealtimeNotificationListener> createState() =>
      _RealtimeNotificationListenerState();
}

class _RealtimeNotificationListenerState
    extends ConsumerState<RealtimeNotificationListener>
    with WidgetsBindingObserver {
  StreamSubscription<RealtimeNotificationEvent>? _eventSub;
  ProviderSubscription<NotificationSocketClient>? _providerSub;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _providerSub = ref.listenManual<NotificationSocketClient>(
      notificationSocketProvider,
      (_, socket) {
        _eventSub?.cancel();
        _eventSub = socket.events.listen(_showBanner);
      },
      fireImmediately: true,
    );
  }

  void _showBanner(RealtimeNotificationEvent event) {
    globalMessengerKey.currentState
      ?..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          behavior: SnackBarBehavior.floating,
          duration: const Duration(seconds: 5),
          content: Text(
            '${event.notification.title}\n${event.notification.content}',
            maxLines: 3,
            overflow: TextOverflow.ellipsis,
          ),
          action: SnackBarAction(
            label: 'Xem',
            onPressed: () => globalNavigatorKey.currentState?.push(
              MaterialPageRoute<void>(
                builder: (_) => const NotificationsPage(),
              ),
            ),
          ),
        ),
      );
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      ref.read(notificationSocketProvider).connect();
      ref.invalidate(notificationsProvider);
    }
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _eventSub?.cancel();
    _providerSub?.close();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => widget.child;
}
