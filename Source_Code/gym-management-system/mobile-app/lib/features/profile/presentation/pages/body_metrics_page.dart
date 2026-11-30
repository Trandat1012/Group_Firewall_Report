import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../providers/profile_provider.dart';
import '../../../gym/presentation/widgets/gym_widgets.dart';

class BodyMetricsPage extends ConsumerWidget {
  const BodyMetricsPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final profile = ref.watch(profileProvider);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Chỉ số cơ thể'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
      ),
      body: profile.when(
        loading: () => const LoadingOrError(),
        error: (error, _) => LoadingOrError(
          error: error,
          onRetry: () => ref.invalidate(profileProvider),
        ),
        data: (value) => RefreshIndicator(
          onRefresh: () => ref.refresh(profileProvider.future),
          child: ListView(
            physics: const AlwaysScrollableScrollPhysics(),
            padding: const EdgeInsets.all(16),
            children: [
              const Text(
                'Tổng quan cơ thể',
                style: TextStyle(
                  fontSize: 20,
                  fontWeight: FontWeight.w800,
                  color: Color(0xFF202638),
                ),
              ),
              const SizedBox(height: 6),
              const Text(
                'Theo dõi các chỉ số nền tảng để điều chỉnh mục tiêu luyện tập phù hợp.',
                style: TextStyle(color: Color(0xFF676E80), height: 1.4),
              ),
              const SizedBox(height: 20),
              _MetricCard(
                icon: Icons.height_rounded,
                title: 'Chiều cao',
                value: value.height == null
                    ? 'Chưa cập nhật'
                    : '${value.height} cm',
                color: const Color(0xFF1768F7),
              ),
              const SizedBox(height: 12),
              _MetricCard(
                icon: Icons.monitor_weight_rounded,
                title: 'Cân nặng',
                value: value.weight == null
                    ? 'Chưa cập nhật'
                    : '${value.weight} kg',
                color: const Color(0xFF00A884),
              ),
              const SizedBox(height: 12),
              _MetricCard(
                icon: Icons.speed_rounded,
                title: 'Chỉ số BMI',
                value: value.bmi == null ? 'Chưa cập nhật' : '${value.bmi}',
                color: const Color(0xFFFF8A00),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _MetricCard extends StatelessWidget {
  const _MetricCard({
    required this.icon,
    required this.title,
    required this.value,
    required this.color,
  });

  final IconData icon;
  final String title;
  final String value;
  final Color color;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.all(18),
    decoration: BoxDecoration(
      color: Colors.white,
      borderRadius: BorderRadius.circular(16),
      border: Border.all(color: const Color(0xFFE6E9F2)),
      boxShadow: const [
        BoxShadow(
          color: Color(0x0A000000),
          blurRadius: 10,
          offset: Offset(0, 4),
        ),
      ],
    ),
    child: Row(
      children: [
        Container(
          width: 52,
          height: 52,
          decoration: BoxDecoration(
            color: color.withValues(alpha: .1),
            borderRadius: BorderRadius.circular(14),
          ),
          child: Icon(icon, color: color, size: 28),
        ),
        const SizedBox(width: 16),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(title, style: const TextStyle(color: Color(0xFF73798B))),
              const SizedBox(height: 5),
              Text(
                value,
                style: const TextStyle(
                  fontSize: 19,
                  fontWeight: FontWeight.w800,
                  color: Color(0xFF202638),
                ),
              ),
            ],
          ),
        ),
      ],
    ),
  );
}
