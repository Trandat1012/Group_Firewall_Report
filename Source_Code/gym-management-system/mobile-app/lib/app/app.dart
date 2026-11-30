import 'package:flutter/material.dart';
import 'package:flutter/gestures.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../core/theme/app_theme.dart';
import '../features/auth/presentation/pages/login_page.dart';
import '../features/auth/presentation/pages/change_password_page.dart';
import '../features/auth/presentation/providers/auth_provider.dart';
import '../features/home/presentation/pages/home_page.dart';
import '../features/notification/presentation/realtime_notification_listener.dart';

final GlobalKey<NavigatorState> globalNavigatorKey = GlobalKey<NavigatorState>();
final GlobalKey<ScaffoldMessengerState> globalMessengerKey =
    GlobalKey<ScaffoldMessengerState>();

class GymManagementApp extends ConsumerWidget {
  const GymManagementApp({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) => MaterialApp(
    navigatorKey: globalNavigatorKey,
    scaffoldMessengerKey: globalMessengerKey,
    debugShowCheckedModeBanner: false,
    title: 'PulseFit',
    theme: AppTheme.light,
    scrollBehavior: const MaterialScrollBehavior().copyWith(
      dragDevices: {
        PointerDeviceKind.touch,
        PointerDeviceKind.mouse,
        PointerDeviceKind.stylus,
        PointerDeviceKind.unknown,
      },
    ),
    builder: (context, child) => child ?? const SizedBox.shrink(),
    home: ref
        .watch(authProvider)
        .when(
          loading: () =>
              const Scaffold(body: Center(child: CircularProgressIndicator())),
          error: (_, _) => const LoginPage(),
          data: (auth) {
            if (!auth.isAuthenticated) return const LoginPage();
            if (auth.mustChangePassword) {
              return const ChangePasswordPage();
            }
            return const RealtimeNotificationListener(child: HomePage());
          },
        ),
  );
}
