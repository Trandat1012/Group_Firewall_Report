import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../domain/gym_models.dart';
import '../providers/gym_providers.dart';
import '../widgets/gym_widgets.dart';

class MemberTrainersPage extends ConsumerWidget {
  const MemberTrainersPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final trainers = ref.watch(trainersProvider);
    return Scaffold(
      backgroundColor: AppTheme.background,
      appBar: AppBar(
        title: const Text('Huấn luyện viên'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
      ),
      body: RefreshIndicator(
        onRefresh: () => ref.refresh(trainersProvider.future),
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(14, 14, 14, 30),
          children: [
            const Text(
              'Chọn người đồng hành phù hợp với mục tiêu của bạn',
              style: TextStyle(fontSize: 12, color: Color(0xFF73798B)),
            ),
            const SizedBox(height: 16),
            trainers.when(
              loading: () =>
                  const SizedBox(height: 300, child: LoadingOrError()),
              error: (error, _) => SizedBox(
                height: 300,
                child: LoadingOrError(
                  error: error,
                  onRetry: () => ref.invalidate(trainersProvider),
                ),
              ),
              data: (items) => items.isEmpty
                  ? const EmptyState(
                      icon: Icons.sports_gymnastics,
                      message: 'Danh sách huấn luyện viên đang được cập nhật',
                    )
                  : Column(
                      children: items
                          .map((trainer) => _TrainerCard(trainer: trainer))
                          .toList(),
                    ),
            ),
          ],
        ),
      ),
    );
  }
}

class _TrainerCard extends StatelessWidget {
  const _TrainerCard({required this.trainer});
  final TrainerInfo trainer;
  @override
  Widget build(BuildContext context) => Container(
    margin: const EdgeInsets.only(bottom: 12),
    padding: const EdgeInsets.all(14),
    decoration: BoxDecoration(
      color: Colors.white,
      borderRadius: BorderRadius.circular(14),
      boxShadow: const [BoxShadow(color: Color(0x0D000000), blurRadius: 8)],
    ),
    child: Row(
      children: [
        AvatarImage(name: trainer.fullName, url: trainer.avatarUrl, radius: 34),
        const SizedBox(width: 13),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                trainer.fullName,
                style: const TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.w800,
                ),
              ),
              const SizedBox(height: 5),
              Text(
                trainer.specialization,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(fontSize: 12, color: AppTheme.primary),
              ),
              const SizedBox(height: 7),
              Row(
                children: [
                  const Icon(
                    Icons.workspace_premium_outlined,
                    size: 14,
                    color: Color(0xFFE08A16),
                  ),
                  Text(
                    ' ${trainer.experienceYears} năm',
                    style: const TextStyle(fontSize: 11),
                  ),
                  const SizedBox(width: 12),
                  const Icon(
                    Icons.star_rounded,
                    size: 16,
                    color: Color(0xFFFFB800),
                  ),
                  Text(
                    ' ${trainer.averageRating.toStringAsFixed(1)} (${trainer.reviewCount})',
                    style: const TextStyle(fontSize: 11),
                  ),
                ],
              ),
            ],
          ),
        ),
        IconButton(
          onPressed: () => Navigator.of(context).push(
            MaterialPageRoute(
              builder: (_) => TrainerDetailPage(trainer: trainer),
            ),
          ),
          icon: const Icon(
            Icons.arrow_forward_ios_rounded,
            size: 17,
            color: AppTheme.primary,
          ),
        ),
      ],
    ),
  );
}

class TrainerDetailPage extends ConsumerWidget {
  const TrainerDetailPage({super.key, required this.trainer});
  final TrainerInfo trainer;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final slots = ref.watch(trainerAvailabilityProvider(trainer.id));
    return Scaffold(
      appBar: AppBar(
        title: const Text('Thông tin huấn luyện viên'),
        backgroundColor: AppTheme.background,
      ),
      body: RefreshIndicator(
        onRefresh: () =>
            ref.refresh(trainerAvailabilityProvider(trainer.id).future),
        child: ListView(
          padding: const EdgeInsets.fromLTRB(14, 8, 14, 30),
          children: [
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
                    name: trainer.fullName,
                    url: trainer.avatarUrl,
                    radius: 42,
                  ),
                  const SizedBox(width: 15),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          trainer.fullName,
                          style: const TextStyle(
                            color: Colors.white,
                            fontSize: 20,
                            fontWeight: FontWeight.w800,
                          ),
                        ),
                        const SizedBox(height: 5),
                        Text(
                          trainer.specialization,
                          style: const TextStyle(
                            color: Color(0xFFDCE8FF),
                            fontSize: 12,
                          ),
                        ),
                        const SizedBox(height: 8),
                        Row(
                          children: [
                            const Icon(
                              Icons.star_rounded,
                              color: Color(0xFFFFD76A),
                              size: 18,
                            ),
                            Text(
                              ' ${trainer.averageRating.toStringAsFixed(1)} • ${trainer.experienceYears} năm kinh nghiệm',
                              style: const TextStyle(
                                color: Colors.white,
                                fontSize: 11,
                              ),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 18),
            const SectionTitle('Giới thiệu'),
            const SizedBox(height: 8),
            Text(
              trainer.biography.isEmpty ? 'Chưa cập nhật' : trainer.biography,
              style: const TextStyle(height: 1.5, color: Color(0xFF4D5365)),
            ),
            const SizedBox(height: 10),
            _InfoRow(
              Icons.verified_outlined,
              'Chứng chỉ',
              trainer.certificate.isEmpty
                  ? 'Chưa cập nhật'
                  : trainer.certificate,
            ),
            const SizedBox(height: 20),
            const SectionTitle('Lịch khả dụng'),
            const SizedBox(height: 5),
            const Text(
              'Chọn khung giờ 60 phút để gửi yêu cầu đặt lịch',
              style: TextStyle(fontSize: 12, color: Color(0xFF73798B)),
            ),
            const SizedBox(height: 12),
            slots.when(
              loading: () =>
                  const SizedBox(height: 180, child: LoadingOrError()),
              error: (error, _) => SizedBox(
                height: 180,
                child: LoadingOrError(
                  error: error,
                  onRetry: () =>
                      ref.invalidate(trainerAvailabilityProvider(trainer.id)),
                ),
              ),
              data: (items) => items.isEmpty
                  ? const EmptyState(
                      icon: Icons.event_busy_outlined,
                      message: 'PT chưa có lịch khả dụng trong thời gian tới',
                    )
                  : _AvailabilityList(trainer: trainer, slots: items),
            ),
          ],
        ),
      ),
    );
  }
}

class _InfoRow extends StatelessWidget {
  const _InfoRow(this.icon, this.label, this.value);
  final IconData icon;
  final String label;
  final String value;
  @override
  Widget build(BuildContext context) => Row(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Icon(icon, size: 20, color: AppTheme.primary),
      const SizedBox(width: 9),
      Expanded(
        child: RichText(
          text: TextSpan(
            style: const TextStyle(fontSize: 12, color: Color(0xFF4D5365)),
            children: [
              TextSpan(
                text: '$label: ',
                style: const TextStyle(fontWeight: FontWeight.w700),
              ),
              TextSpan(text: value),
            ],
          ),
        ),
      ),
    ],
  );
}

class _AvailabilityList extends ConsumerWidget {
  const _AvailabilityList({required this.trainer, required this.slots});
  final TrainerInfo trainer;
  final List<AvailabilitySlot> slots;
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final dates = <String, List<AvailabilitySlot>>{};
    for (final slot in slots) {
      dates.putIfAbsent(formatDate(slot.startAt), () => []).add(slot);
    }
    return Column(
      children: dates.entries
          .map(
            (entry) => Container(
              width: double.infinity,
              margin: const EdgeInsets.only(bottom: 10),
              padding: const EdgeInsets.all(13),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(13),
                boxShadow: const [
                  BoxShadow(color: Color(0x0A000000), blurRadius: 6),
                ],
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    entry.key,
                    style: const TextStyle(fontWeight: FontWeight.w800),
                  ),
                  const SizedBox(height: 10),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: entry.value
                        .map(
                          (slot) => OutlinedButton.icon(
                            onPressed: () => _book(context, ref, slot),
                            icon: const Icon(Icons.schedule, size: 15),
                            label: Text(
                              '${formatTime(slot.startAt)} - ${formatTime(slot.endAt)}',
                            ),
                            style: OutlinedButton.styleFrom(
                              foregroundColor: AppTheme.primary,
                              side: const BorderSide(color: Color(0xFFB9C9F8)),
                            ),
                          ),
                        )
                        .toList(),
                  ),
                ],
              ),
            ),
          )
          .toList(),
    );
  }

  Future<void> _book(
    BuildContext context,
    WidgetRef ref,
    AvailabilitySlot slot,
  ) async {
    final goal = await showDialog<String>(
      context: context,
      builder: (context) => _BookingGoalDialog(trainer: trainer, slot: slot),
    );
    if (goal == null || !context.mounted) return;
    try {
      await ref.read(gymRepositoryProvider).book(slot.id, notes: goal);
      ref.invalidate(trainerAvailabilityProvider(trainer.id));
      ref.invalidate(memberBookingsProvider);
      if (context.mounted) {
        showMessage(context, 'Đã gửi yêu cầu đặt lịch đến PT');
      }
    } catch (error) {
      if (context.mounted) {
        showMessage(context, friendlyError(error), error: true);
      }
    }
  }
}

class _BookingGoalDialog extends StatefulWidget {
  const _BookingGoalDialog({
    required this.trainer,
    required this.slot,
  });

  final TrainerInfo trainer;
  final AvailabilitySlot slot;

  @override
  State<_BookingGoalDialog> createState() => _BookingGoalDialogState();
}

class _BookingGoalDialogState extends State<_BookingGoalDialog> {
  final _controller = TextEditingController();

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
    title: const Row(
      children: [
        Icon(Icons.calendar_today_rounded, color: AppTheme.primary, size: 20),
        SizedBox(width: 8),
        Text('Đặt lịch với PT', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
      ],
    ),
    content: SingleChildScrollView(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: const Color(0xFFF0F4FF),
              borderRadius: BorderRadius.circular(12),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  widget.trainer.fullName,
                  style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 14),
                ),
                const SizedBox(height: 4),
                Text(
                  '${formatDateTime(widget.slot.startAt)} - ${formatTime(widget.slot.endAt)}',
                  style: const TextStyle(fontSize: 12, color: Color(0xFF4D5365)),
                ),
              ],
            ),
          ),
          const SizedBox(height: 16),
          const Text(
            'Mục tiêu tập luyện',
            style: TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
          ),
          const SizedBox(height: 6),
          TextField(
            controller: _controller,
            maxLines: 3,
            maxLength: 250,
            decoration: InputDecoration(
              hintText: 'Ví dụ: Tập cơ ngực & tay sau, giảm mỡ, cải thiện thể lực...',
              hintStyle: const TextStyle(fontSize: 12, color: Color(0xFF9AA1B2)),
              border: OutlineInputBorder(borderRadius: BorderRadius.circular(10)),
              contentPadding: const EdgeInsets.all(12),
            ),
          ),
        ],
      ),
    ),
    actions: [
      TextButton(
        onPressed: () => Navigator.pop(context, null),
        child: const Text('Để sau'),
      ),
      FilledButton.icon(
        onPressed: () => Navigator.pop(context, _controller.text.trim()),
        icon: const Icon(Icons.send_rounded, size: 16),
        label: const Text('Gửi yêu cầu'),
      ),
    ],
  );
}
