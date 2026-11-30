import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../auth/domain/auth_user.dart';
import '../../../auth/presentation/providers/auth_provider.dart';
import '../providers/gym_providers.dart';
import '../widgets/gym_widgets.dart';

class AccountPage extends ConsumerWidget {
  const AccountPage({super.key, required this.user});
  final AuthUser user;
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final trainer = user.role == UserRole.trainer
        ? ref.watch(trainerProfileProvider)
        : null;
    return ListView(
      padding: const EdgeInsets.fromLTRB(14, 18, 14, 100),
      children: [
        const SectionTitle('Tài khoản'),
        const SizedBox(height: 16),
        Container(
          padding: const EdgeInsets.all(18),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(16),
            gradient: const LinearGradient(
              colors: [Color(0xFF0878FF), Color(0xFF284ED8)],
            ),
          ),
          child: Row(
            children: [
              AvatarImage(
                name: user.fullName,
                url: trainer?.value?.avatarUrl,
                radius: 39,
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      user.fullName,
                      style: const TextStyle(
                        color: Colors.white,
                        fontSize: 20,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      user.role == UserRole.trainer
                          ? 'HUẤN LUYỆN VIÊN'
                          : 'HỘI VIÊN',
                      style: const TextStyle(
                        color: Color(0xFFDCE8FF),
                        fontSize: 10,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 16),
        _InfoCard(
          children: [
            _ProfileRow(Icons.phone_outlined, 'Số điện thoại', user.phone),
            _ProfileRow(Icons.email_outlined, 'Email', user.email),
            if (trainer != null)
              ...trainer.when(
                loading: () => const [
                  _ProfileRow(Icons.more_horiz, 'Hồ sơ PT', 'Đang tải...'),
                ],
                error: (_, _) => const [
                  _ProfileRow(
                    Icons.error_outline,
                    'Hồ sơ PT',
                    'Không thể tải dữ liệu',
                  ),
                ],
                data: (value) => [
                  _ProfileRow(
                    Icons.badge_outlined,
                    'Mã nhân viên',
                    value.employeeCode,
                  ),
                  _ProfileRow(
                    Icons.fitness_center,
                    'Chuyên môn',
                    value.specialization,
                  ),
                  _ProfileRow(
                    Icons.workspace_premium_outlined,
                    'Kinh nghiệm',
                    '${value.experienceYears} năm',
                  ),
                  _ProfileRow(
                    Icons.verified_outlined,
                    'Chứng chỉ',
                    value.certificate.isEmpty
                        ? 'Chưa cập nhật'
                        : value.certificate,
                  ),
                  _ProfileRow(
                    Icons.calendar_today_outlined,
                    'Ngày vào làm',
                    value.hireDate == null
                        ? 'Chưa cập nhật'
                        : '${value.hireDate!.day}/${value.hireDate!.month}/${value.hireDate!.year}',
                  ),
                  _ProfileRow(
                    Icons.notes_outlined,
                    'Giới thiệu',
                    value.biography.isEmpty ? 'Chưa cập nhật' : value.biography,
                  ),
                ],
              ),
          ],
        ),
        const SizedBox(height: 16),
        SizedBox(
          width: double.infinity,
          child: OutlinedButton.icon(
            onPressed: () => _logout(context, ref),
            icon: const Icon(Icons.logout),
            label: const Text('Đăng xuất'),
            style: OutlinedButton.styleFrom(
              foregroundColor: const Color(0xFFD74848),
              side: const BorderSide(color: Color(0xFFF0B8B8)),
              padding: const EdgeInsets.symmetric(vertical: 13),
            ),
          ),
        ),
        if (user.role == UserRole.trainer) ...[
          const SizedBox(height: 9),
          const Center(
            child: Text(
              'Thông tin hồ sơ do quản trị viên cập nhật',
              style: TextStyle(fontSize: 10, color: Color(0xFF8D94A5)),
            ),
          ),
        ],
      ],
    );
  }

  Future<void> _logout(BuildContext context, WidgetRef ref) async {
    final accepted = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Đăng xuất'),
        content: const Text('Bạn có chắc muốn kết thúc phiên đăng nhập?'),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Hủy'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Đăng xuất'),
          ),
        ],
      ),
    );
    if (accepted == true) await ref.read(authProvider.notifier).logout();
  }
}

class _InfoCard extends StatelessWidget {
  const _InfoCard({required this.children});
  final List<Widget> children;
  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 15),
    decoration: BoxDecoration(
      color: Colors.white,
      borderRadius: BorderRadius.circular(14),
      boxShadow: const [BoxShadow(color: Color(0x0D000000), blurRadius: 8)],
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
    padding: const EdgeInsets.symmetric(vertical: 13),
    child: Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Icon(icon, size: 20, color: AppTheme.primary),
        const SizedBox(width: 11),
        SizedBox(
          width: 96,
          child: Text(
            label,
            style: const TextStyle(fontSize: 12, color: Color(0xFF73798B)),
          ),
        ),
        Expanded(
          child: Text(
            value,
            style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w700),
          ),
        ),
      ],
    ),
  );
}
