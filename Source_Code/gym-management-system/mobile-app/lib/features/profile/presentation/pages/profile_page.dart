import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../auth/domain/auth_user.dart';
import '../../../auth/presentation/providers/auth_provider.dart';
import '../../../gym/presentation/widgets/gym_widgets.dart';
import '../../data/models/member_profile_model.dart';
import '../providers/profile_provider.dart';

class ProfilePage extends ConsumerWidget {
  const ProfilePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final profile = ref.watch(profileProvider);
    final auth = ref.watch(authProvider).value;
    final isMember = auth?.session?.user.role == UserRole.member;

    return profile.when(
      loading: () => const LoadingOrError(),
      error: (error, _) => LoadingOrError(
        error: error,
        onRetry: () => ref.invalidate(profileProvider),
      ),
      data: (value) => RefreshIndicator(
        onRefresh: () => ref.refresh(profileProvider.future),
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(16, 16, 16, 110),
          children: [
            const Text(
              'Tài khoản',
              style: TextStyle(
                fontSize: 24,
                fontWeight: FontWeight.w900,
                color: Color(0xFF1F2937),
              ),
            ),
            const SizedBox(height: 14),
            _Header(profile: value),
            const SizedBox(height: 22),
            const _SectionHeader(
              icon: Icons.badge_outlined,
              title: 'Thông tin cá nhân',
            ),
            const SizedBox(height: 10),
            _InfoCard(
              children: [
                _ProfileRow(Icons.phone_outlined, 'Số điện thoại', value.phone),
                _ProfileRow(Icons.email_outlined, 'Email', value.email),
                _ProfileRow(
                  Icons.person_outline,
                  'Giới tính',
                  _genderLabel(value.gender),
                ),
                _ProfileRow(
                  Icons.cake_outlined,
                  'Ngày sinh',
                  value.birthDate ?? 'Chưa cập nhật',
                ),
                _ProfileRow(
                  Icons.location_on_outlined,
                  'Địa chỉ',
                  value.address ?? 'Chưa cập nhật',
                ),
                _ProfileRow(
                  Icons.calendar_today_outlined,
                  'Ngày tham gia',
                  value.joinDate ?? 'Chưa cập nhật',
                ),
              ],
            ),
            if (isMember && value.activePackageName != null) ...[
              const SizedBox(height: 22),
              const _SectionHeader(
                icon: Icons.workspace_premium_outlined,
                title: 'Gói tập hiện tại',
              ),
              const SizedBox(height: 10),
              _PackageCard(
                name: value.activePackageName!,
                isOnHold: value.activePackageStatus == 'ON_HOLD',
                status: value.activePackageStatus == 'ON_HOLD'
                    ? 'Đang bảo lưu'
                    : value.activePackageStatus == 'ACTIVE'
                    ? 'Đang hoạt động'
                    : 'Chưa xác định',
                endDate: value.membershipEndDate ?? 'Không có',
              ),
            ],
            const SizedBox(height: 24),
            Material(
              color: const Color(0xFFFFF5F5),
              borderRadius: BorderRadius.circular(16),
              child: InkWell(
                onTap: () => _logout(context, ref),
                borderRadius: BorderRadius.circular(16),
                child: const Padding(
                  padding: EdgeInsets.symmetric(horizontal: 16, vertical: 14),
                  child: Row(
                    children: [
                      Icon(Icons.logout_rounded, color: Color(0xFFD74848)),
                      SizedBox(width: 12),
                      Expanded(
                        child: Text(
                          'Đăng xuất',
                          style: TextStyle(
                            color: Color(0xFFD74848),
                            fontWeight: FontWeight.w800,
                          ),
                        ),
                      ),
                      Icon(
                        Icons.chevron_right_rounded,
                        color: Color(0xFFD74848),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  static String _genderLabel(String gender) => switch (gender) {
    'MALE' => 'Nam',
    'FEMALE' => 'Nữ',
    _ => 'Khác',
  };

  Future<void> _logout(BuildContext context, WidgetRef ref) async {
    final accepted = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Đăng xuất'),
        content: const Text('Bạn có chắc muốn kết thúc phiên đăng nhập?'),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialogContext, false),
            child: const Text('Hủy'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(dialogContext, true),
            child: const Text('Đăng xuất'),
          ),
        ],
      ),
    );
    if (accepted == true) await ref.read(authProvider.notifier).logout();
  }
}

class _Header extends StatelessWidget {
  const _Header({required this.profile});
  final MemberProfileModel profile;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.all(20),
    decoration: BoxDecoration(
      borderRadius: BorderRadius.circular(24),
      gradient: const LinearGradient(
        begin: Alignment.topLeft,
        end: Alignment.bottomRight,
        colors: [Color(0xFF1768F7), Color(0xFF4338CA)],
      ),
      boxShadow: const [
        BoxShadow(
          color: Color(0x33245DE8),
          blurRadius: 20,
          offset: Offset(0, 10),
        ),
      ],
    ),
    child: Row(
      children: [
        AvatarImage(name: profile.fullName, url: profile.avatarUrl, radius: 36),
        const SizedBox(width: 14),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                profile.fullName,
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 20,
                  fontWeight: FontWeight.w800,
                ),
              ),
              const SizedBox(height: 4),
              Text(
                profile.memberCode ?? 'HỘI VIÊN',
                style: const TextStyle(
                  color: Color(0xFFE6ECFF),
                  fontSize: 11,
                  fontWeight: FontWeight.w700,
                  letterSpacing: .4,
                ),
              ),
            ],
          ),
        ),
      ],
    ),
  );
}

class _InfoCard extends StatelessWidget {
  const _InfoCard({required this.children});
  final List<Widget> children;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 2),
    decoration: BoxDecoration(
      color: Colors.white,
      borderRadius: BorderRadius.circular(20),
      border: Border.all(color: const Color(0xFFE8ECF4)),
      boxShadow: const [
        BoxShadow(
          color: Color(0x0A1D2A57),
          blurRadius: 14,
          offset: Offset(0, 5),
        ),
      ],
    ),
    child: Column(children: children),
  );
}

class _ProfileRow extends StatelessWidget {
  const _ProfileRow(this.icon, this.label, this.value);
  final IconData icon;
  final String label;
  final String value;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 12),
    child: Row(
      children: [
        Container(
          width: 38,
          height: 38,
          decoration: BoxDecoration(
            color: AppTheme.primary.withValues(alpha: .08),
            borderRadius: BorderRadius.circular(11),
          ),
          child: Icon(icon, size: 19, color: AppTheme.primary),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                label,
                style: const TextStyle(fontSize: 11, color: Color(0xFF8A91A3)),
              ),
              const SizedBox(height: 3),
              Text(
                value,
                style: const TextStyle(
                  fontSize: 13,
                  color: Color(0xFF202638),
                  fontWeight: FontWeight.w700,
                ),
              ),
            ],
          ),
        ),
      ],
    ),
  );
}

class _SectionHeader extends StatelessWidget {
  const _SectionHeader({required this.icon, required this.title});

  final IconData icon;
  final String title;

  @override
  Widget build(BuildContext context) => Row(
    children: [
      Icon(icon, size: 19, color: AppTheme.primary),
      const SizedBox(width: 8),
      Text(
        title,
        style: const TextStyle(
          fontSize: 16,
          fontWeight: FontWeight.w900,
          color: Color(0xFF202638),
        ),
      ),
    ],
  );
}

class _PackageCard extends StatelessWidget {
  const _PackageCard({
    required this.name,
    required this.status,
    required this.endDate,
    required this.isOnHold,
  });

  final String name;
  final String status;
  final String endDate;
  final bool isOnHold;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.all(18),
    decoration: BoxDecoration(
      borderRadius: BorderRadius.circular(20),
      gradient: const LinearGradient(
        colors: [Color(0xFFF0F5FF), Color(0xFFF8F6FF)],
      ),
      border: Border.all(color: const Color(0xFFDCE5FF)),
    ),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Container(
              width: 44,
              height: 44,
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(13),
              ),
              child: const Icon(
                Icons.workspace_premium_rounded,
                color: AppTheme.primary,
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Text(
                name,
                style: const TextStyle(
                  fontSize: 15,
                  fontWeight: FontWeight.w900,
                  color: Color(0xFF202638),
                ),
              ),
            ),
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 5),
              decoration: BoxDecoration(
                color: isOnHold
                    ? const Color(0xFFFFF4E5)
                    : const Color(0xFFDFF7EA),
                borderRadius: BorderRadius.circular(20),
              ),
              child: Text(
                status,
                style: TextStyle(
                  fontSize: 10,
                  color: isOnHold
                      ? const Color(0xFF8A5700)
                      : const Color(0xFF158058),
                  fontWeight: FontWeight.w800,
                ),
              ),
            ),
          ],
        ),
        const SizedBox(height: 16),
        Row(
          children: [
            const Icon(
              Icons.event_available_outlined,
              size: 18,
              color: Color(0xFF64748B),
            ),
            const SizedBox(width: 7),
            Text(
              isOnHold ? 'Hạn mới sau bảo lưu' : 'Sử dụng đến',
              style: const TextStyle(fontSize: 12, color: Color(0xFF64748B)),
            ),
            const Spacer(),
            Text(
              endDate,
              style: const TextStyle(
                fontSize: 13,
                fontWeight: FontWeight.w800,
                color: Color(0xFF202638),
              ),
            ),
          ],
        ),
      ],
    ),
  );
}
