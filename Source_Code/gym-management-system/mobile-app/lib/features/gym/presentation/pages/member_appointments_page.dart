import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../domain/gym_models.dart';
import '../providers/gym_providers.dart';
import '../widgets/gym_widgets.dart';

class MemberAppointmentsPage extends ConsumerStatefulWidget {
  const MemberAppointmentsPage({super.key});
  @override
  ConsumerState<MemberAppointmentsPage> createState() =>
      _MemberAppointmentsPageState();
}

class _MemberAppointmentsPageState
    extends ConsumerState<MemberAppointmentsPage> {
  int filter = 0;
  @override
  Widget build(BuildContext context) {
    final bookings = ref.watch(memberBookingsProvider);
    return RefreshIndicator(
      onRefresh: () => ref.refresh(memberBookingsProvider.future),
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 110),
        children: [
          const Text(
            'Lịch hẹn',
            style: TextStyle(
              fontSize: 24,
              fontWeight: FontWeight.w900,
              color: Color(0xFF202638),
            ),
          ),
          const SizedBox(height: 5),
          const Text(
            'Theo dõi và quản lý các buổi tập với PT',
            style: TextStyle(fontSize: 12, color: Color(0xFF73798B)),
          ),
          const SizedBox(height: 16),
          SegmentedButton<int>(
            segments: const [
              ButtonSegment(
                value: 0,
                icon: Icon(Icons.upcoming_outlined, size: 17),
                label: Text('Sắp tới'),
              ),
              ButtonSegment(
                value: 1,
                icon: Icon(Icons.check_circle_outline, size: 17),
                label: Text('Đã tập'),
              ),
              ButtonSegment(
                value: 2,
                icon: Icon(Icons.event_busy_outlined, size: 17),
                label: Text('Đã hủy'),
              ),
            ],
            selected: {filter},
            showSelectedIcon: false,
            onSelectionChanged: (value) => setState(() => filter = value.first),
          ),
          const SizedBox(height: 14),
          bookings.when(
            loading: () => const SizedBox(height: 300, child: LoadingOrError()),
            error: (error, _) => SizedBox(
              height: 300,
              child: LoadingOrError(
                error: error,
                onRetry: () => ref.invalidate(memberBookingsProvider),
              ),
            ),
            data: (items) {
              final now = DateTime.now();
              final visible =
                  items.where((item) {
                    if (filter == 1) {
                      return item.status == BookingStatus.completed;
                    }
                    if (filter == 2) {
                      return _isCancelledStatus(item.status) ||
                          (item.startAt.isBefore(now) &&
                              item.status != BookingStatus.completed);
                    }
                    return item.startAt.isAfter(now) &&
                        (item.status == BookingStatus.pending ||
                            item.status == BookingStatus.confirmed);
                  }).toList()..sort(
                    (a, b) => filter == 0
                        ? a.startAt.compareTo(b.startAt)
                        : b.startAt.compareTo(a.startAt),
                  );
              if (visible.isEmpty) {
                return EmptyState(
                  icon: Icons.calendar_month_outlined,
                  message: filter == 0
                      ? 'Bạn chưa có lịch tập sắp tới'
                      : filter == 1
                      ? 'Bạn chưa có buổi tập đã hoàn thành'
                      : 'Bạn chưa có lịch tập bị hủy',
                );
              }
              return Column(
                children: visible
                    .map((booking) => _MemberBookingCard(booking: booking))
                    .toList(),
              );
            },
          ),
        ],
      ),
    );
  }
}

class _MemberBookingCard extends ConsumerWidget {
  const _MemberBookingCard({required this.booking});
  final PtBooking booking;
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final canCancel =
        (booking.status == BookingStatus.pending ||
            booking.status == BookingStatus.confirmed) &&
        DateTime.now().isBefore(
          booking.startAt.subtract(const Duration(minutes: 60)),
        );
    final canReview =
        booking.status == BookingStatus.completed &&
        booking.ratingStars == null;
    final hasWorkoutPlan =
        booking.status == BookingStatus.confirmed ||
        booking.status == BookingStatus.completed;
    final presentation = _BookingPresentation.from(booking.status);
    final day = booking.startAt.day.toString().padLeft(2, '0');
    final month = booking.startAt.month.toString().padLeft(2, '0');
    return Container(
      margin: const EdgeInsets.only(bottom: 13),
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
      child: Material(
        color: Colors.transparent,
        child: InkWell(
          borderRadius: BorderRadius.circular(20),
          onTap: hasWorkoutPlan ? () => _viewWorkout(context, ref) : null,
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
          Row(
            children: [
              Container(
                width: 48,
                height: 54,
                decoration: BoxDecoration(
                  color: const Color(0xFFF0F4FF),
                  borderRadius: BorderRadius.circular(14),
                ),
                child: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    Text(
                      day,
                      style: const TextStyle(
                        fontSize: 18,
                        fontWeight: FontWeight.w900,
                        color: AppTheme.primary,
                      ),
                    ),
                    Text(
                      'TH $month',
                      style: const TextStyle(
                        fontSize: 9,
                        color: Color(0xFF64748B),
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      booking.trainerName,
                      style: const TextStyle(
                        fontSize: 15,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                    const SizedBox(height: 5),
                    Row(
                      children: [
                        AvatarImage(
                          name: booking.trainerName,
                          url: booking.trainerAvatarUrl,
                          radius: 10,
                        ),
                        const SizedBox(width: 5),
                        Text(
                          '${formatTime(booking.startAt)} – ${formatTime(booking.endAt)}',
                          style: const TextStyle(
                            fontSize: 12,
                            color: Color(0xFF64748B),
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 6),
                decoration: BoxDecoration(
                  color: presentation.color.withValues(alpha: .1),
                  borderRadius: BorderRadius.circular(20),
                ),
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Icon(
                      presentation.icon,
                      size: 13,
                      color: presentation.color,
                    ),
                    const SizedBox(width: 4),
                    Text(
                      presentation.label,
                      style: TextStyle(
                        fontSize: 9,
                        color: presentation.color,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
          if (booking.rejectionReason != null ||
              booking.cancelReason != null) ...[
            const SizedBox(height: 12),
            Container(
              width: double.infinity,
              padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 9),
              decoration: BoxDecoration(
                color: const Color(0xFFFFF5F5),
                borderRadius: BorderRadius.circular(10),
              ),
              child: Text(
                booking.rejectionReason ?? booking.cancelReason!,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(fontSize: 11, color: Color(0xFFB54747)),
              ),
            ),
          ],
          const SizedBox(height: 10),
          Container(
            width: double.infinity,
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              color: const Color(0xFFF8FAFC),
              borderRadius: BorderRadius.circular(10),
              border: Border.all(color: const Color(0xFFE8ECF4)),
            ),
            child: Row(
              children: [
                const Icon(Icons.flag_rounded, size: 15, color: AppTheme.primary),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    (booking.memberNotes != null && booking.memberNotes!.trim().isNotEmpty)
                        ? 'Mục tiêu: ${booking.memberNotes}'
                        : 'Mục tiêu: Theo giáo án PT',
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      fontSize: 12,
                      color: Color(0xFF334155),
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                ),
              ],
            ),
          ),
          if (booking.status == BookingStatus.completed &&
              booking.ratingStars != null) ...[
            const SizedBox(height: 12),
            Row(
              children: [
                const Icon(
                  Icons.star_rounded,
                  size: 17,
                  color: Color(0xFFFFB800),
                ),
                Text(
                  ' ${booking.ratingStars}/5 · Đánh giá của bạn',
                  style: const TextStyle(fontWeight: FontWeight.w700),
                ),
              ],
            ),
          ],
          if (hasWorkoutPlan || canCancel || canReview) ...[
            const Divider(height: 22),
            Row(
              children: [
                if (hasWorkoutPlan)
                  OutlinedButton.icon(
                    onPressed: () => _viewWorkout(context, ref),
                    icon: const Icon(Icons.fitness_center_rounded, size: 16),
                    label: const Text('Xem bài tập'),
                    style: OutlinedButton.styleFrom(
                      foregroundColor: AppTheme.primary,
                      side: const BorderSide(color: Color(0xFFC7D7FE)),
                    ),
                  ),
                const Spacer(),
                if (canCancel)
                  OutlinedButton.icon(
                    onPressed: () => _cancel(context, ref),
                    icon: const Icon(Icons.close, size: 16),
                    label: const Text('Hủy lịch'),
                  ),
                if (canReview) ...[
                  const SizedBox(width: 8),
                  FilledButton.icon(
                    onPressed: () => _review(context, ref),
                    icon: const Icon(Icons.star_outline, size: 17),
                    label: const Text('Đánh giá'),
                  ),
                ],
              ],
            ),
          ],
        ],
      ),
    ),
  ),
),
);
  }

  Future<void> _viewWorkout(BuildContext context, WidgetRef ref) async {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (ctx) => _MemberWorkoutModal(
        booking: booking,
        future: ref.read(gymRepositoryProvider).workout(booking.id),
      ),
    );
  }

  Future<void> _cancel(BuildContext context, WidgetRef ref) async {
    final reason = await _reasonDialog(
      context,
      'Hủy lịch tập',
      'Nhập lý do hủy lịch',
    );
    if (reason == null || !context.mounted) return;
    try {
      await ref.read(gymRepositoryProvider).cancelMember(booking.id, reason);
      refreshGymData(ref);
      if (context.mounted) {
        showMessage(context, 'Đã hủy lịch và mở lại khung giờ');
      }
    } catch (error) {
      if (context.mounted) {
        showMessage(context, friendlyError(error), error: true);
      }
    }
  }

  Future<void> _review(BuildContext context, WidgetRef ref) async {
    final result = await showDialog<(int, String)?>(
      context: context,
      builder: (_) => _ReviewDialog(booking: booking),
    );
    if (result == null || !context.mounted) return;
    try {
      await ref
          .read(gymRepositoryProvider)
          .review(booking.id, result.$1, result.$2);
      ref.invalidate(memberBookingsProvider);
      ref.invalidate(trainersProvider);
      if (context.mounted) {
        showMessage(context, 'Cảm ơn bạn đã gửi đánh giá');
      }
    } catch (error) {
      if (context.mounted) {
        showMessage(context, friendlyError(error), error: true);
      }
    }
  }
}

bool _isCancelledStatus(BookingStatus status) =>
    status == BookingStatus.rejected ||
    status == BookingStatus.cancelledByMember ||
    status == BookingStatus.cancelledByTrainer ||
    status == BookingStatus.expired;

class _BookingPresentation {
  const _BookingPresentation(this.label, this.color, this.icon);

  final String label;
  final Color color;
  final IconData icon;

  factory _BookingPresentation.from(BookingStatus status) => switch (status) {
    BookingStatus.pending => const _BookingPresentation(
      'Chờ PT',
      Color(0xFFD88412),
      Icons.hourglass_top_rounded,
    ),
    BookingStatus.confirmed => const _BookingPresentation(
      'Sắp tới',
      AppTheme.primary,
      Icons.event_available_rounded,
    ),
    BookingStatus.completed => const _BookingPresentation(
      'Đã tập',
      Color(0xFF159A63),
      Icons.check_circle_rounded,
    ),
    _ => const _BookingPresentation(
      'Đã hủy',
      Color(0xFF8A91A3),
      Icons.event_busy_rounded,
    ),
  };
}

class _ReviewDialog extends StatefulWidget {
  const _ReviewDialog({required this.booking});
  final PtBooking booking;
  @override
  State<_ReviewDialog> createState() => _ReviewDialogState();
}

class _ReviewDialogState extends State<_ReviewDialog> {
  int stars = 0;
  late final TextEditingController comment = TextEditingController(text: '');
  @override
  void dispose() {
    comment.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
    title: const Text('Đánh giá PT'),
    content: Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Text(
          widget.booking.trainerName,
          style: const TextStyle(fontWeight: FontWeight.w700),
        ),
        const SizedBox(height: 10),
        Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: List.generate(
            5,
            (index) => IconButton(
              onPressed: () => setState(() => stars = index + 1),
              icon: Icon(
                index < stars ? Icons.star_rounded : Icons.star_outline_rounded,
                color: const Color(0xFFFFB800),
                size: 31,
              ),
            ),
          ),
        ),
        TextField(
          controller: comment,
          maxLines: 3,
          maxLength: 2000,
          decoration: const InputDecoration(
            labelText: 'Nhận xét (không bắt buộc)',
            border: OutlineInputBorder(),
          ),
        ),
      ],
    ),
    actions: [
      TextButton(
        onPressed: () => Navigator.pop(context),
        child: const Text('Hủy'),
      ),
      FilledButton(
        onPressed: stars == 0
            ? null
            : () => Navigator.pop(context, (stars, comment.text)),
        child: const Text('Lưu đánh giá'),
      ),
    ],
  );
}

Future<String?> _reasonDialog(
  BuildContext context,
  String title,
  String hint,
) => showDialog<String>(
  context: context,
  builder: (_) => _ReasonDialog(title: title, hint: hint),
);

class _ReasonDialog extends StatefulWidget {
  const _ReasonDialog({required this.title, required this.hint});

  final String title;
  final String hint;

  @override
  State<_ReasonDialog> createState() => _ReasonDialogState();
}

class _ReasonDialogState extends State<_ReasonDialog> {
  final _formKey = GlobalKey<FormState>();
  final _controller = TextEditingController();

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  void _submit() {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    Navigator.of(context).pop(_controller.text.trim());
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
    title: Text(widget.title),
    content: Form(
      key: _formKey,
      child: TextFormField(
        controller: _controller,
        maxLines: 3,
        maxLength: 500,
        autofocus: true,
        textInputAction: TextInputAction.done,
        onFieldSubmitted: (_) => _submit(),
        validator: (value) => value == null || value.trim().isEmpty
            ? 'Vui lòng nhập lý do'
            : null,
        decoration: InputDecoration(
          hintText: widget.hint,
          border: const OutlineInputBorder(),
        ),
      ),
    ),
    actions: [
      TextButton(
        onPressed: () => Navigator.of(context).pop(),
        child: const Text('Quay lại'),
      ),
      FilledButton(onPressed: _submit, child: const Text('Xác nhận')),
    ],
  );
}

class _MemberWorkoutModal extends StatelessWidget {
  const _MemberWorkoutModal({
    required this.booking,
    required this.future,
  });

  final PtBooking booking;
  final Future<WorkoutLog> future;

  @override
  Widget build(BuildContext context) => SafeArea(
    child: DraggableScrollableSheet(
      expand: false,
      initialChildSize: .72,
      minChildSize: .45,
      maxChildSize: .92,
      builder: (context, controller) => FutureBuilder<WorkoutLog>(
        future: future,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return const Center(child: CircularProgressIndicator());
          }
          if (snapshot.hasError) {
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(20),
                child: Text(
                  'Không thể tải nội dung buổi tập: ${friendlyError(snapshot.error ?? 'Đã có lỗi xảy ra')}',
                  textAlign: TextAlign.center,
                  style: const TextStyle(color: Colors.redAccent),
                ),
              ),
            );
          }
          final log = snapshot.data;
          final exercises = log?.exercises ?? const [];

          return ListView(
            controller: controller,
            padding: const EdgeInsets.fromLTRB(18, 4, 18, 24),
            children: [
              const Text(
                'Giáo án buổi tập',
                style: TextStyle(
                  fontSize: 21,
                  fontWeight: FontWeight.w900,
                  color: Color(0xFF202638),
                ),
              ),
              const SizedBox(height: 5),
              Text(
                '${formatDate(booking.startAt)} · ${formatTime(booking.startAt)} – ${formatTime(booking.endAt)} · PT ${booking.trainerName}',
                style: const TextStyle(fontSize: 12, color: Color(0xFF64748B)),
              ),
              const SizedBox(height: 18),
              if (exercises.isEmpty)
                const EmptyState(
                  icon: Icons.edit_note_rounded,
                  message: 'Huấn luyện viên chưa lên danh sách bài tập cho buổi này',
                )
              else
                ...List.generate(
                  exercises.length,
                  (index) {
                    final ex = exercises[index];
                    return Container(
                      margin: const EdgeInsets.only(bottom: 10),
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: const Color(0xFFF8FAFC),
                        borderRadius: BorderRadius.circular(16),
                        border: Border.all(color: const Color(0xFFE8ECF4)),
                      ),
                      child: Row(
                        children: [
                          Container(
                            width: 38,
                            height: 38,
                            alignment: Alignment.center,
                            decoration: BoxDecoration(
                              color: AppTheme.primary.withValues(alpha: 0.1),
                              borderRadius: BorderRadius.circular(10),
                            ),
                            child: Text(
                              '${index + 1}',
                              style: const TextStyle(
                                fontWeight: FontWeight.w800,
                                color: AppTheme.primary,
                              ),
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  ex.exerciseName,
                                  style: const TextStyle(
                                    fontSize: 15,
                                    fontWeight: FontWeight.w700,
                                    color: Color(0xFF202638),
                                  ),
                                ),
                                const SizedBox(height: 4),
                                Text(
                                  'Nhóm cơ: ${ex.muscleGroup}',
                                  style: const TextStyle(
                                    fontSize: 12,
                                    color: Color(0xFF64748B),
                                  ),
                                ),
                              ],
                            ),
                          ),
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                            decoration: BoxDecoration(
                              color: Colors.white,
                              borderRadius: BorderRadius.circular(20),
                              border: Border.all(color: const Color(0xFFE8ECF4)),
                            ),
                            child: Text(
                              '${ex.sets} hiệp × ${ex.reps} lần',
                              style: const TextStyle(
                                fontSize: 12,
                                fontWeight: FontWeight.w700,
                                color: AppTheme.primary,
                              ),
                            ),
                          ),
                        ],
                      ),
                    );
                  },
                ),
            ],
          );
        },
      ),
    ),
  );
}
