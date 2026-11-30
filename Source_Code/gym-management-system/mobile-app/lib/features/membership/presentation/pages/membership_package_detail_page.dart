import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../gym/presentation/widgets/gym_widgets.dart';
import '../../../gym/presentation/providers/gym_providers.dart';
import '../../../payment/presentation/providers/payment_provider.dart';
import '../../data/models/membership_package_model.dart';

import '../../../profile/presentation/providers/profile_provider.dart';
import '../widgets/package_artwork.dart';

class MembershipPackageDetailPage extends ConsumerWidget {
  const MembershipPackageDetailPage({
    super.key,
    required this.pkg,
    this.isGuest = false,
  });

  final MembershipPackageModel pkg;
  final bool isGuest;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final profile = isGuest ? null : ref.watch(profileProvider).value;
    final isCurrentPackage = profile?.activePackageId == pkg.id;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Chi tiết gói tập'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            ClipRRect(
              borderRadius: BorderRadius.circular(16),
              child: AspectRatio(
                aspectRatio: 16 / 9,
                child: Image.asset(
                  PackageArtwork.forPackage(pkg),
                  fit: BoxFit.cover,
                ),
              ),
            ),
            const SizedBox(height: 16),
            Container(
              padding: const EdgeInsets.all(20),
              decoration: BoxDecoration(
                color: const Color(0xFFF0F4FF),
                borderRadius: BorderRadius.circular(16),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.center,
                children: [
                  Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 10,
                      vertical: 4,
                    ),
                    decoration: BoxDecoration(
                      color: AppTheme.primary.withValues(alpha: 0.1),
                      borderRadius: BorderRadius.circular(8),
                    ),
                    child: Text(
                      pkg.packageCode,
                      style: const TextStyle(
                        fontSize: 12,
                        color: AppTheme.primary,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                  const SizedBox(height: 12),
                  Text(
                    pkg.name,
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      fontSize: 24,
                      fontWeight: FontWeight.w800,
                      color: Color(0xFF202638),
                    ),
                  ),
                  const SizedBox(height: 8),
                  Text(
                    pkg.priceFormatted,
                    style: const TextStyle(
                      fontSize: 28,
                      fontWeight: FontWeight.w800,
                      color: AppTheme.primary,
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 24),
            const SectionTitle('Mô tả gói tập'),
            const SizedBox(height: 12),
            Text(
              pkg.description.isNotEmpty
                  ? pkg.description
                  : 'Gói tập này chưa có mô tả chi tiết.',
              style: const TextStyle(
                fontSize: 14,
                color: Color(0xFF4D5365),
                height: 1.5,
              ),
            ),
            const SizedBox(height: 24),
            const SectionTitle('Quyền lợi bao gồm'),
            const SizedBox(height: 16),
            Container(
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(14),
                boxShadow: const [
                  BoxShadow(color: Color(0x0D000000), blurRadius: 8),
                ],
              ),
              child: Column(
                children: [
                  _DetailRow(
                    icon: Icons.calendar_today_outlined,
                    label: 'Thời gian sử dụng',
                    value: pkg.durationLabel,
                  ),
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 12),
                    child: Divider(color: Color(0xFFF0F1FF), height: 1),
                  ),
                  _DetailRow(
                    icon: Icons.sports_gymnastics_outlined,
                    label: 'Buổi tập với Huấn luyện viên',
                    value: pkg.ptSessionsIncluded > 0
                        ? '${pkg.ptSessionsIncluded} buổi'
                        : 'Không bao gồm',
                  ),
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 12),
                    child: Divider(color: Color(0xFFF0F1FF), height: 1),
                  ),
                  const _DetailRow(
                    icon: Icons.check_circle_outline,
                    label: 'Truy cập toàn bộ thiết bị',
                    value: 'Có',
                  ),
                ],
              ),
            ),
            const SizedBox(height: 32),
            if (isGuest)
              SizedBox(
                width: double.infinity,
                child: FilledButton.icon(
                  onPressed: () => Navigator.pop(context),
                  icon: const Icon(Icons.login_rounded),
                  label: const Text(
                    'ĐĂNG NHẬP ĐỂ MUA GÓI',
                    style: TextStyle(fontSize: 15, fontWeight: FontWeight.w700),
                  ),
                  style: FilledButton.styleFrom(
                    padding: const EdgeInsets.symmetric(vertical: 16),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12),
                    ),
                  ),
                ),
              )
            else
              Consumer(
                builder: (context, ref, child) {
                  if (isCurrentPackage) {
                    return SizedBox(
                      width: double.infinity,
                      child: FilledButton.icon(
                        onPressed: null,
                        icon: const Icon(Icons.verified_rounded),
                        label: const Text(
                          'GÓI TẬP ĐANG SỬ DỤNG',
                          style: TextStyle(
                            fontSize: 15,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                        style: FilledButton.styleFrom(
                          padding: const EdgeInsets.symmetric(vertical: 16),
                          shape: RoundedRectangleBorder(
                            borderRadius: BorderRadius.circular(12),
                          ),
                        ),
                      ),
                    );
                  }

                  final paymentState =
                      ref.watch(paymentProvider).value ?? PaymentState();
                  return SizedBox(
                    width: double.infinity,
                    child: FilledButton(
                      onPressed: paymentState.isLoading
                          ? null
                          : () async {
                              final url = await ref
                                  .read(paymentProvider.notifier)
                                  .createVNPayUrl(pkg.id);
                              if (url != null) {
                                final uri = Uri.parse(url);
                                if (await canLaunchUrl(uri)) {
                                  await launchUrl(
                                    uri,
                                    mode: LaunchMode.externalApplication,
                                  );
                                  if (context.mounted) {
                                    showDialog(
                                      context: context,
                                      barrierDismissible: false,
                                      builder: (context) => AlertDialog(
                                        title: const Text('Thanh toán VNPay'),
                                        content: const Text(
                                          'Vui lòng hoàn tất thanh toán trên trình duyệt web, sau đó bấm Xác nhận để tiếp tục.',
                                        ),
                                        actions: [
                                          TextButton(
                                            onPressed: () {
                                              Navigator.of(context).popUntil(
                                                (route) => route.isFirst,
                                              );
                                              ref.invalidate(profileProvider);
                                              ref.invalidate(
                                                notificationsProvider,
                                              );
                                              ScaffoldMessenger.of(context)
                                                  .showSnackBar(
                                                    const SnackBar(
                                                      content: Text(
                                                        'Vui lòng kiểm tra Tài khoản để xem gói tập đã mua.',
                                                      ),
                                                    ),
                                                  );
                                            },
                                            child: const Text(
                                              'Đã hoàn tất thanh toán',
                                            ),
                                          ),
                                        ],
                                      ),
                                    );
                                  }
                                } else {
                                  if (context.mounted) {
                                    showMessage(
                                      context,
                                      'Không thể mở liên kết thanh toán VNPay',
                                    );
                                  }
                                }
                              } else {
                                if (context.mounted) {
                                  showMessage(
                                    context,
                                    ref.read(paymentProvider).value?.error ??
                                        'Đã có lỗi xảy ra',
                                  );
                                }
                              }
                            },
                      style: FilledButton.styleFrom(
                        padding: const EdgeInsets.symmetric(vertical: 16),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12),
                        ),
                      ),
                      child: paymentState.isLoading
                          ? const SizedBox(
                              width: 24,
                              height: 24,
                              child: CircularProgressIndicator(
                                color: Colors.white,
                                strokeWidth: 2,
                              ),
                            )
                          : const Text(
                              'MUA GÓI TẬP NÀY QUA VNPAY',
                              style: TextStyle(
                                fontSize: 15,
                                fontWeight: FontWeight.w700,
                              ),
                            ),
                    ),
                  );
                },
              ),
          ],
        ),
      ),
    );
  }
}

class _DetailRow extends StatelessWidget {
  const _DetailRow({
    required this.icon,
    required this.label,
    required this.value,
  });

  final IconData icon;
  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Icon(icon, size: 20, color: AppTheme.primary),
        const SizedBox(width: 12),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                label,
                style: const TextStyle(fontSize: 12, color: Color(0xFF73798B)),
              ),
              const SizedBox(height: 4),
              Text(
                value,
                style: const TextStyle(
                  fontSize: 14,
                  fontWeight: FontWeight.w600,
                  color: Color(0xFF202638),
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}
