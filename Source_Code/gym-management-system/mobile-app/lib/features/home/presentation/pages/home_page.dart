import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../auth/domain/auth_user.dart';
import '../../../auth/presentation/providers/auth_provider.dart';
import '../../../gym/domain/gym_models.dart';
import '../../../gym/presentation/pages/account_page.dart';
import '../../../gym/presentation/pages/member_appointments_page.dart';
import '../../../gym/presentation/pages/member_trainers_page.dart';
import '../../../gym/presentation/pages/notifications_page.dart';
import '../../../gym/presentation/pages/trainer_availability_page.dart';
import '../../../gym/presentation/pages/trainer_bookings_page.dart';
import '../../../gym/presentation/pages/trainer_measurement_page.dart';
import '../../../gym/presentation/pages/trainer_qr_scanner_page.dart';
import '../../../gym/presentation/providers/gym_providers.dart';
import '../../../gym/presentation/widgets/gym_widgets.dart';
import '../../../profile/presentation/pages/profile_page.dart';
import '../../../profile/presentation/pages/inbody_history_page.dart';
import '../../../profile/presentation/providers/profile_provider.dart';
import '../../../membership/presentation/pages/membership_packages_page.dart';
import '../../../profile/presentation/pages/workout_history_page.dart';
import '../../../membership/presentation/pages/membership_hold_request_page.dart';
import '../../../chat/presentation/providers/chat_provider.dart';

import '../../../profile/presentation/widgets/check_in_qr_dialog.dart';
import '../../../profile/presentation/widgets/add_measurement_dialog.dart';

class HomePage extends ConsumerStatefulWidget {
  const HomePage({super.key});
  @override
  ConsumerState<HomePage> createState() => _HomePageState();
}

class _HomePageState extends ConsumerState<HomePage> {
  int selectedIndex = 0;
  String? activeAccountId;
  final visitedIndexes = <int>{0};

  @override
  Widget build(BuildContext context) {
    final user = ref.watch(authProvider).value?.session?.user;
    if (user == null) return const Scaffold(body: LoadingOrError());
    if (activeAccountId != user.id) {
      activeAccountId = user.id;
      selectedIndex = 0;
      visitedIndexes
        ..clear()
        ..add(0);
    }
    final isTrainer = user.role == UserRole.trainer;
    final memberProfile = user.role == UserRole.member
        ? ref.watch(profileProvider)
        : null;
    final canUseAccessQr =
        memberProfile?.value?.activePackageStatus == 'ACTIVE';
    final pages = isTrainer
        ? <Widget>[
            _Dashboard(user: user, trainer: true, onNavigate: _navigate),
            const TrainerQrScannerPage(),
            AccountPage(user: user),
          ]
        : user.role == UserRole.member
        ? <Widget>[
            _Dashboard(user: user, trainer: false, onNavigate: _navigate),
            const MemberAppointmentsPage(),
            const ProfilePage(),
          ]
        : <Widget>[_OtherRoleDashboard(user: user), AccountPage(user: user)];
    if (selectedIndex >= pages.length) selectedIndex = 0;
    return Scaffold(
      body: SafeArea(
        bottom: false,
        child: IndexedStack(
          index: selectedIndex,
          children: List.generate(pages.length, (index) {
            // QR is intentionally disposed when leaving its tab so its
            // countdown cannot keep rebuilding in the background.
            if (isTrainer && index == 1 && selectedIndex != index) {
              return const SizedBox.shrink();
            }
            return visitedIndexes.contains(index)
                ? pages[index]
                : const SizedBox.shrink();
          }),
        ),
      ),
      floatingActionButton:
          user.role == UserRole.member && selectedIndex == 0 && canUseAccessQr
          ? FloatingActionButton.extended(
              onPressed: () {
                showDialog(
                  context: context,
                  builder: (_) => const CheckInQRDialog(),
                );
              },
              backgroundColor: AppTheme.primary,
              icon: const Icon(Icons.qr_code_rounded, color: Colors.white),
              label: const Text(
                'Mã vào cổng',
                style: TextStyle(
                  color: Colors.white,
                  fontWeight: FontWeight.bold,
                ),
              ),
            )
          : null,
      bottomNavigationBar: SafeArea(
        top: false,
        minimum: const EdgeInsets.fromLTRB(12, 0, 12, 10),
        child: Container(
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(24),
            border: Border.all(color: const Color(0xFFE8ECF5)),
            boxShadow: const [
              BoxShadow(
                color: Color(0x1A1D2A57),
                blurRadius: 20,
                offset: Offset(0, 8),
              ),
            ],
          ),
          clipBehavior: Clip.antiAlias,
          child: NavigationBar(
            height: 66,
            backgroundColor: Colors.transparent,
            elevation: 0,
            selectedIndex: selectedIndex,
            indicatorColor: const Color(0xFFE7EDFF),
            onDestinationSelected: _navigate,
            labelBehavior: NavigationDestinationLabelBehavior.alwaysShow,
            destinations: isTrainer
                ? const [
                    NavigationDestination(
                      icon: Icon(Icons.home_outlined),
                      selectedIcon: Icon(Icons.home),
                      label: 'Trang chủ',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.qr_code_scanner_outlined),
                      selectedIcon: Icon(Icons.qr_code_scanner_rounded),
                      label: 'QR ra vào',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.account_circle_outlined),
                      label: 'Tài khoản',
                    ),
                  ]
                : user.role == UserRole.member
                ? const [
                    NavigationDestination(
                      icon: Icon(Icons.home_outlined),
                      selectedIcon: Icon(Icons.home),
                      label: 'Trang chủ',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.calendar_month_outlined),
                      label: 'Lịch hẹn',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.account_circle_outlined),
                      selectedIcon: Icon(Icons.account_circle),
                      label: 'Tài khoản',
                    ),
                  ]
                : const [
                    NavigationDestination(
                      icon: Icon(Icons.home_outlined),
                      label: 'Trang chủ',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.account_circle_outlined),
                      label: 'Tài khoản',
                    ),
                  ],
          ),
        ),
      ),
    );
  }

  void _navigate(int index) {
    setState(() {
      selectedIndex = index;
      visitedIndexes.add(index);
    });

    final user = ref.read(authProvider).value?.session?.user;
    if (user != null) {
      String contextName = 'Trang chủ';
      if (user.role == UserRole.trainer) {
        if (index == 1) contextName = 'Khả dụng';
        if (index == 2) contextName = 'Lịch dạy';
        if (index == 3) contextName = 'Thông báo';
        if (index == 4) contextName = 'Tài khoản';
      } else if (user.role == UserRole.member) {
        if (index == 1) contextName = 'Danh sách PT';
        if (index == 2) contextName = 'Lịch hẹn PT';
        if (index == 3) contextName = 'Thông báo';
        if (index == 4) contextName = 'Tài khoản';
      } else {
        if (index == 1) contextName = 'Tài khoản';
      }
      ref.read(chatContextProvider.notifier).setContext(contextName);
    }
  }
}

class _OtherRoleDashboard extends StatelessWidget {
  const _OtherRoleDashboard({required this.user});
  final AuthUser user;

  @override
  Widget build(BuildContext context) => ListView(
    padding: const EdgeInsets.fromLTRB(14, 8, 14, 100),
    children: [
      _Greeting(user: user),
      const SizedBox(height: 18),
      Container(
        padding: const EdgeInsets.all(18),
        decoration: BoxDecoration(
          color: const Color(0xFFF0F1FF),
          borderRadius: BorderRadius.circular(14),
        ),
        child: const Row(
          children: [
            Icon(Icons.verified_user_outlined, color: AppTheme.primary),
            SizedBox(width: 10),
            Expanded(
              child: Text(
                'Các chức năng vận hành đầy đủ được cung cấp trên Web Console.',
                style: TextStyle(color: Color(0xFF4D5365)),
              ),
            ),
          ],
        ),
      ),
    ],
  );
}

class _Dashboard extends ConsumerWidget {
  const _Dashboard({
    required this.user,
    required this.trainer,
    required this.onNavigate,
  });
  final AuthUser user;
  final bool trainer;
  final ValueChanged<int> onNavigate;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final bookings = trainer
        ? ref.watch(trainerBookingsProvider)
        : ref.watch(memberBookingsProvider);
    final memberProfile = trainer ? null : ref.watch(profileProvider);
    final unreadNotifications =
        ref
            .watch(notificationsProvider)
            .value
            ?.where((item) => !item.read)
            .length ??
        0;
    return RefreshIndicator(
      onRefresh: () {
        ref.invalidate(notificationsProvider);
        if (!trainer) ref.invalidate(profileProvider);
        return trainer
            ? ref.refresh(trainerBookingsProvider.future).then<void>((_) {})
            : ref.refresh(memberBookingsProvider.future).then<void>((_) {});
      },
      child: ListView(
        padding: const EdgeInsets.fromLTRB(14, 8, 14, 100),
        children: [
          _Greeting(
            user: user,
            unreadNotifications: unreadNotifications,
            onNotificationTap: () => Navigator.push(
              context,
              MaterialPageRoute(builder: (_) => const NotificationsPage()),
            ),
          ),
          const SizedBox(height: 15),
          _HeroCard(
            trainer: trainer,
            bookings: bookings.value ?? const [],
            packageStatus: memberProfile?.value?.activePackageStatus,
            profileLoading: memberProfile?.isLoading ?? false,
            profileError: memberProfile?.hasError ?? false,
          ),
          const SizedBox(height: 25),
          const SectionTitle('Tiện ích'),
          const SizedBox(height: 12),
          if (trainer)
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Expanded(
                  child: _Utility(
                    icon: Icons.event_available_rounded,
                    label: 'Khả dụng',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => const TrainerAvailabilityPage(),
                      ),
                    ),
                  ),
                ),
                Expanded(
                  child: _Utility(
                    icon: Icons.mark_email_unread_rounded,
                    label: 'Yêu cầu',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => const TrainerBookingsPage(),
                      ),
                    ),
                  ),
                ),
                Expanded(
                  child: _Utility(
                    icon: Icons.calendar_month_rounded,
                    label: 'Lịch dạy',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) =>
                            const TrainerBookingsPage(initialTab: 1),
                      ),
                    ),
                  ),
                ),
                Expanded(
                  child: _Utility(
                    icon: Icons.monitor_heart_rounded,
                    label: 'Đo Body',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => const TrainerMeasurementPage(),
                      ),
                    ),
                  ),
                ),
              ],
            )
          else
            SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  _Utility(
                    icon: Icons.smart_toy_outlined,
                    label: 'Trợ lý AI',
                    onTap: () {
                      showDialog(
                        context: context,
                        builder: (ctx) => AlertDialog(
                          shape: RoundedRectangleBorder(
                            borderRadius: BorderRadius.circular(16),
                          ),
                          title: const Row(
                            children: [
                              Icon(Icons.smart_toy_outlined, color: AppTheme.primary),
                              SizedBox(width: 8),
                              Text(
                                'Sắp ra mắt',
                                style: TextStyle(
                                  fontSize: 18,
                                  fontWeight: FontWeight.bold,
                                ),
                              ),
                            ],
                          ),
                          content: const Text(
                            'Tính năng Trợ lý AI Hướng dẫn sử dụng app đang được phát triển và sẽ sớm ra mắt trong các phiên bản tiếp theo!',
                            style: TextStyle(fontSize: 14),
                          ),
                          actions: [
                            TextButton(
                              onPressed: () => Navigator.pop(ctx),
                              child: const Text(
                                'Đã hiểu',
                                style: TextStyle(fontWeight: FontWeight.bold),
                              ),
                            ),
                          ],
                        ),
                      );
                    },
                  ),
                  const SizedBox(width: 16),
                  _Utility(
                    icon: Icons.person_search_rounded,
                    label: 'Chọn PT',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => const MemberTrainersPage(),
                      ),
                    ),
                  ),
                  const SizedBox(width: 16),
                  _Utility(
                    icon: Icons.workspace_premium_rounded,
                    label: 'Gói tập',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => const MembershipPackagesPage(),
                      ),
                    ),
                  ),
                  const SizedBox(width: 16),
                  _Utility(
                    icon: Icons.fitness_center_rounded,
                    label: 'Lịch sử tập',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => const WorkoutHistoryPage(),
                      ),
                    ),
                  ),
                  const SizedBox(width: 16),
                  _Utility(
                    icon: Icons.insights_rounded,
                    label: 'Lịch sử Body',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => const InBodyHistoryPage(),
                      ),
                    ),
                  ),
                  const SizedBox(width: 16),
                  _Utility(
                    icon: Icons.pause_circle_filled_rounded,
                    label: 'Bảo lưu',
                    onTap: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (_) => const MembershipHoldRequestPage(),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          const SizedBox(height: 25),
          SectionTitle(trainer ? 'Lịch dạy sắp tới' : 'Lịch hẹn sắp tới'),
          const SizedBox(height: 11),
          bookings.when(
            loading: () => const SizedBox(height: 120, child: LoadingOrError()),
            error: (error, _) =>
                SizedBox(height: 120, child: LoadingOrError(error: error)),
            data: (items) {
              final upcoming =
                  items
                      .where(
                        (item) =>
                            item.startAt.isAfter(DateTime.now()) &&
                            (item.status == BookingStatus.pending ||
                                item.status == BookingStatus.confirmed),
                      )
                      .toList()
                    ..sort((a, b) => a.startAt.compareTo(b.startAt));
              return upcoming.isEmpty
                  ? EmptyState(
                      icon: Icons.event_note_outlined,
                      message: trainer
                          ? 'Chưa có lịch dạy sắp tới'
                          : 'Bạn chưa có lịch PT sắp tới',
                    )
                  : _UpcomingCard(
                      booking: upcoming.first,
                      trainer: trainer,
                      onTap: () => trainer
                          ? Navigator.push(
                              context,
                              MaterialPageRoute(
                                builder: (_) =>
                                    const TrainerBookingsPage(initialTab: 1),
                              ),
                            )
                          : onNavigate(1),
                    );
            },
          ),
        ],
      ),
    );
  }
}

class _Greeting extends StatelessWidget {
  const _Greeting({
    required this.user,
    this.onNotificationTap,
    this.unreadNotifications,
  });
  final AuthUser user;
  final VoidCallback? onNotificationTap;
  final int? unreadNotifications;
  @override
  Widget build(BuildContext context) => Row(
    children: [
      InkWell(
        onTap: null,
        borderRadius: BorderRadius.circular(30),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            AvatarImage(name: user.fullName, radius: 22),
            const SizedBox(width: 10),
            Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text(
                  'Xin chào,',
                  style: TextStyle(fontSize: 12, color: Color(0xFF676E80)),
                ),
                Text(
                  user.fullName,
                  style: const TextStyle(
                    fontSize: 20,
                    fontWeight: FontWeight.w800,
                    color: Color(0xFF202638),
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
      const Spacer(),
      if (onNotificationTap != null)
        Stack(
          clipBehavior: Clip.none,
          children: [
            Material(
              color: const Color(0xFFE7EDFF),
              borderRadius: BorderRadius.circular(15),
              child: InkWell(
                onTap: onNotificationTap,
                borderRadius: BorderRadius.circular(15),
                child: const SizedBox(
                  width: 44,
                  height: 44,
                  child: Icon(
                    Icons.notifications_none_rounded,
                    color: AppTheme.primary,
                    size: 24,
                  ),
                ),
              ),
            ),
            if ((unreadNotifications ?? 0) > 0)
              Positioned(
                right: -2,
                top: -3,
                child: Container(
                  constraints: const BoxConstraints(
                    minWidth: 18,
                    minHeight: 18,
                  ),
                  padding: const EdgeInsets.symmetric(horizontal: 5),
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    color: const Color(0xFFEF4444),
                    borderRadius: BorderRadius.circular(9),
                    border: Border.all(color: Colors.white, width: 2),
                  ),
                  child: Text(
                    (unreadNotifications ?? 0) > 9
                        ? '9+'
                        : '${unreadNotifications ?? 0}',
                    style: const TextStyle(
                      color: Colors.white,
                      fontSize: 9,
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                ),
              ),
          ],
        )
      else
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 5),
          decoration: BoxDecoration(
            color: const Color(0xFFE7EDFF),
            borderRadius: BorderRadius.circular(12),
          ),
          child: Text(
            user.role == UserRole.trainer ? 'PT' : 'MEMBER',
            style: const TextStyle(
              fontSize: 9,
              color: AppTheme.primary,
              fontWeight: FontWeight.w800,
            ),
          ),
        ),
    ],
  );
}

class _HeroCard extends StatelessWidget {
  const _HeroCard({
    required this.trainer,
    required this.bookings,
    this.packageStatus,
    this.profileLoading = false,
    this.profileError = false,
  });
  final bool trainer;
  final List<PtBooking> bookings;
  final String? packageStatus;
  final bool profileLoading;
  final bool profileError;

  String get _memberTitle {
    if (profileLoading) return 'ĐANG KIỂM TRA GÓI TẬP';
    if (profileError) return 'KHÔNG THỂ TẢI GÓI TẬP';
    if (packageStatus == 'ON_HOLD') return 'GÓI TẬP ĐANG BẢO LƯU';
    if (packageStatus != 'ACTIVE') return 'CHƯA CÓ GÓI TẬP';
    final remaining = bookings.isEmpty
        ? null
        : bookings.first.remainingPtSessions;
    return remaining == null
        ? 'SẴN SÀNG LUYỆN TẬP'
        : '$remaining LƯỢT PT CÒN LẠI';
  }

  String get _memberSubtitle {
    if (profileLoading) return 'Đang đồng bộ thông tin hội viên';
    if (profileError) return 'Kéo xuống để tải lại thông tin gói tập';
    if (packageStatus == 'ON_HOLD') {
      return 'Mã vào cổng tạm khóa trong thời gian bảo lưu';
    }
    if (packageStatus != 'ACTIVE') {
      return 'Đăng ký gói tập để bắt đầu luyện tập';
    }
    return 'Đặt lịch với huấn luyện viên phù hợp với bạn';
  }

  @override
  Widget build(BuildContext context) {
    final pending = bookings
        .where((item) => item.status == BookingStatus.pending)
        .length;
    final confirmed = bookings
        .where(
          (item) =>
              item.status == BookingStatus.confirmed &&
              item.startAt.isAfter(DateTime.now()),
        )
        .length;
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(14),
        gradient: const LinearGradient(
          colors: [Color(0xFF0878FF), Color(0xFF284ED8)],
        ),
        boxShadow: const [
          BoxShadow(
            color: Color(0x55245DE8),
            blurRadius: 12,
            offset: Offset(0, 7),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            trainer ? 'TỔNG QUAN LỊCH DẠY' : 'GÓI TẬP HIỆN TẠI',
            style: const TextStyle(color: Color(0xFFDCE8FF), fontSize: 11),
          ),
          const SizedBox(height: 11),
          Text(
            trainer ? '$confirmed BUỔI SẮP TỚI' : _memberTitle,
            style: const TextStyle(
              color: Colors.white,
              fontSize: 28,
              fontWeight: FontWeight.w800,
            ),
          ),
          const SizedBox(height: 7),
          Text(
            trainer ? '$pending yêu cầu đang chờ xác nhận' : _memberSubtitle,
            style: const TextStyle(color: Color(0xFFDCE8FF), fontSize: 11),
          ),
        ],
      ),
    );
  }
}

class _Utility extends StatelessWidget {
  const _Utility({
    required this.icon,
    required this.label,
    required this.onTap,
  });
  final IconData icon;
  final String label;
  final VoidCallback onTap;
  @override
  Widget build(BuildContext context) => InkWell(
    onTap: onTap,
    borderRadius: BorderRadius.circular(13),
    child: SizedBox(
      width: 78,
      child: Column(
        children: [
          Container(
            width: 52,
            height: 52,
            decoration: BoxDecoration(
              color: const Color(0xFFE9EEFF),
              borderRadius: BorderRadius.circular(13),
            ),
            child: Icon(icon, color: AppTheme.primary, size: 27),
          ),
          const SizedBox(height: 7),
          Text(
            label,
            maxLines: 2,
            textAlign: TextAlign.center,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 10,
              height: 1.2,
              fontWeight: FontWeight.w700,
            ),
          ),
        ],
      ),
    ),
  );
}

class _UpcomingCard extends StatelessWidget {
  const _UpcomingCard({
    required this.booking,
    required this.trainer,
    required this.onTap,
  });
  final PtBooking booking;
  final bool trainer;
  final VoidCallback onTap;
  @override
  Widget build(BuildContext context) => InkWell(
    onTap: onTap,
    borderRadius: BorderRadius.circular(14),
    child: Container(
      padding: const EdgeInsets.all(13),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(14),
        boxShadow: const [BoxShadow(color: Color(0x0D000000), blurRadius: 8)],
      ),
      child: Row(
        children: [
          AvatarImage(
            name: trainer ? booking.memberName : booking.trainerName,
            url: trainer ? booking.memberAvatarUrl : booking.trainerAvatarUrl,
            radius: 27,
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  trainer ? booking.memberName : booking.trainerName,
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w800,
                  ),
                ),
                const SizedBox(height: 6),
                Text(
                  '${formatTime(booking.startAt)} - ${formatTime(booking.endAt)} • ${formatDate(booking.startAt)}',
                  style: const TextStyle(fontSize: 11),
                ),
              ],
            ),
          ),
          StatusChip(booking.status),
        ],
      ),
    ),
  );
}
