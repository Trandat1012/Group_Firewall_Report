import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../domain/gym_models.dart';
import '../providers/gym_providers.dart';
import '../widgets/gym_widgets.dart';
import 'trainer_workout_editor_page.dart';

class TrainerBookingsPage extends ConsumerStatefulWidget {
  const TrainerBookingsPage({super.key, this.initialTab = 0});

  final int initialTab;
  @override
  ConsumerState<TrainerBookingsPage> createState() =>
      _TrainerBookingsPageState();
}

class _TrainerBookingsPageState extends ConsumerState<TrainerBookingsPage> {
  late int tab;

  @override
  void initState() {
    super.initState();
    tab = widget.initialTab;
  }

  @override
  Widget build(BuildContext context) {
    final bookings = ref.watch(trainerBookingsProvider);
    return Scaffold(
      backgroundColor: const Color(0xFFF7F8FC),
      appBar: AppBar(
        title: const Text('Lịch dạy và yêu cầu'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
      ),
      body: RefreshIndicator(
        onRefresh: () => ref.refresh(trainerBookingsProvider.future),
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(14, 16, 14, 32),
          children: [
            Container(
              padding: const EdgeInsets.all(18),
              decoration: BoxDecoration(
                gradient: const LinearGradient(
                  colors: [Color(0xFF1768F7), Color(0xFF4F62C9)],
                ),
                borderRadius: BorderRadius.circular(22),
                boxShadow: const [
                  BoxShadow(
                    color: Color(0x33245DE8),
                    blurRadius: 18,
                    offset: Offset(0, 8),
                  ),
                ],
              ),
              child: const Row(
                children: [
                  Icon(
                    Icons.calendar_month_rounded,
                    size: 36,
                    color: Colors.white,
                  ),
                  SizedBox(width: 14),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Quản lý lịch dạy',
                          style: TextStyle(
                            color: Colors.white,
                            fontSize: 19,
                            fontWeight: FontWeight.w900,
                          ),
                        ),
                        SizedBox(height: 4),
                        Text(
                          'Xử lý yêu cầu và cập nhật nội dung từng buổi tập.',
                          style: TextStyle(
                            color: Color(0xFFDCE8FF),
                            height: 1.35,
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 16),
            SegmentedButton<int>(
              segments: const [
                ButtonSegment(
                  value: 0,
                  icon: Icon(Icons.inbox_outlined),
                  label: Text('Yêu cầu'),
                ),
                ButtonSegment(
                  value: 1,
                  icon: Icon(Icons.calendar_month_outlined),
                  label: Text('Toàn bộ lịch'),
                ),
              ],
              selected: {tab},
              showSelectedIcon: false,
              style: ButtonStyle(
                minimumSize: const WidgetStatePropertyAll(Size.fromHeight(46)),
                shape: WidgetStatePropertyAll(
                  RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(14),
                  ),
                ),
                side: const WidgetStatePropertyAll(
                  BorderSide(color: Color(0xFFDCE3F1)),
                ),
                backgroundColor: WidgetStateProperty.resolveWith(
                  (states) => states.contains(WidgetState.selected)
                      ? const Color(0xFFE8EEFF)
                      : Colors.white,
                ),
              ),
              onSelectionChanged: (value) => setState(() => tab = value.first),
            ),
            const SizedBox(height: 14),
            bookings.when(
              loading: () =>
                  const SizedBox(height: 300, child: LoadingOrError()),
              error: (error, _) => SizedBox(
                height: 300,
                child: LoadingOrError(
                  error: error,
                  onRetry: () => ref.invalidate(trainerBookingsProvider),
                ),
              ),
              data: (items) {
                final visible = tab == 0
                    ? items
                          .where((item) => item.status == BookingStatus.pending)
                          .toList()
                    : items;
                if (visible.isEmpty) {
                  return EmptyState(
                    icon: tab == 0
                        ? Icons.inbox_outlined
                        : Icons.calendar_month_outlined,
                    message: tab == 0
                        ? 'Không có yêu cầu đang chờ xử lý'
                        : 'Bạn chưa có lịch dạy nào',
                  );
                }
                return Column(
                  children: visible
                      .map((booking) => _TrainerBookingCard(booking: booking))
                      .toList(),
                );
              },
            ),
          ],
        ),
      ),
    );
  }
}

class _TrainerBookingCard extends ConsumerWidget {
  const _TrainerBookingCard({required this.booking});
  final PtBooking booking;
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final canComplete =
        booking.status == BookingStatus.confirmed &&
        !DateTime.now().isBefore(booking.endAt);
    return Container(
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: const Color(0xFFE7EBF4)),
        boxShadow: const [
          BoxShadow(
            color: Color(0x101D2A57),
            blurRadius: 16,
            offset: Offset(0, 6),
          ),
        ],
      ),
      child: Column(
        children: [
          InkWell(
            onTap: () => _showMember(context),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                AvatarImage(
                  name: booking.memberName,
                  url: booking.memberAvatarUrl,
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        booking.memberName,
                        style: const TextStyle(
                          fontSize: 15,
                          fontWeight: FontWeight.w800,
                        ),
                      ),
                      const SizedBox(height: 6),
                      Row(
                        children: [
                          const Icon(
                            Icons.schedule,
                            size: 15,
                            color: AppTheme.primary,
                          ),
                          const SizedBox(width: 5),
                          Text(
                            '${formatTime(booking.startAt)} - ${formatTime(booking.endAt)} • ${formatDate(booking.startAt)}',
                            style: const TextStyle(fontSize: 11),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
                StatusChip(booking.status),
              ],
            ),
          ),
          const SizedBox(height: 12),
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: const Color(0xFFF6F8FE),
              borderRadius: BorderRadius.circular(14),
              border: Border.all(color: const Color(0xFFE2E8F8)),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    const Icon(Icons.flag_rounded, size: 16, color: AppTheme.primary),
                    const SizedBox(width: 8),
                    const Text(
                      'Thông tin yêu cầu buổi tập:',
                      style: TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.bold,
                        color: Color(0xFF202638),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                Text(
                  (booking.memberNotes != null && booking.memberNotes!.trim().isNotEmpty)
                      ? booking.memberNotes!
                      : 'Học viên chưa ghi chú mục tiêu riêng (Mặc định tập theo giáo án PT)',
                  style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w600,
                    color: (booking.memberNotes != null && booking.memberNotes!.trim().isNotEmpty)
                        ? const Color(0xFF0F4CD9)
                        : const Color(0xFF64748B),
                  ),
                ),
                if (booking.memberPhone.isNotEmpty) ...[
                  const SizedBox(height: 6),
                  Row(
                    children: [
                      const Icon(Icons.phone_outlined, size: 13, color: Color(0xFF73798B)),
                      const SizedBox(width: 6),
                      Text(
                        'SĐT: ${booking.memberPhone}',
                        style: const TextStyle(fontSize: 11, color: Color(0xFF64748B)),
                      ),
                    ],
                  ),
                ],
              ],
            ),
          ),
          if (booking.rejectionReason != null ||
              booking.cancelReason != null) ...[
            const SizedBox(height: 9),
            Align(
              alignment: Alignment.centerLeft,
              child: Text(
                'Lý do: ${booking.rejectionReason ?? booking.cancelReason}',
                style: const TextStyle(fontSize: 11, color: Color(0xFFD74848)),
              ),
            ),
          ],
          if (booking.status == BookingStatus.pending ||
              booking.status == BookingStatus.confirmed) ...[
            const Divider(height: 22),
            Wrap(
              alignment: WrapAlignment.end,
              spacing: 8,
              runSpacing: 8,
              children: [
                if (booking.status == BookingStatus.pending) ...[
                  OutlinedButton(
                    onPressed: () => _reasonAction(context, ref, false),
                    child: const Text('Từ chối'),
                  ),
                  FilledButton.icon(
                    onPressed: () => _confirm(context, ref),
                    icon: const Icon(Icons.check, size: 17),
                    label: const Text('Xác nhận'),
                  ),
                ],
                if (booking.status == BookingStatus.confirmed) ...[
                  OutlinedButton.icon(
                    onPressed: () => _reasonAction(context, ref, true),
                    icon: const Icon(Icons.close, size: 16),
                    label: const Text('Hủy lịch'),
                  ),
                  FilledButton.icon(
                    onPressed: canComplete
                        ? () => _complete(context, ref)
                        : null,
                    icon: const Icon(Icons.task_alt, size: 17),
                    label: const Text('Hoàn thành'),
                  ),
                ],
              ],
            ),
            if (booking.status == BookingStatus.confirmed && !canComplete)
              const Align(
                alignment: Alignment.centerRight,
                child: Text(
                  'Có thể hoàn thành sau giờ kết thúc',
                  style: TextStyle(fontSize: 9, color: Color(0xFF8D94A5)),
                ),
              ),
          ],
          if (booking.status == BookingStatus.confirmed ||
              booking.status == BookingStatus.completed) ...[
            const Divider(height: 22),
            SizedBox(
              width: double.infinity,
              child: OutlinedButton.icon(
                onPressed: () => Navigator.push(
                  context,
                  MaterialPageRoute(
                    builder: (_) => TrainerWorkoutEditorPage(booking: booking),
                  ),
                ),
                icon: const Icon(Icons.fitness_center_rounded, size: 18),
                label: Text(
                  booking.status == BookingStatus.completed
                      ? 'Cập nhật nội dung buổi tập'
                      : 'Chuẩn bị nội dung buổi tập',
                ),
              ),
            ),
          ],
        ],
      ),
    );
  }

  Future<void> _confirm(BuildContext context, WidgetRef ref) async {
    try {
      await ref.read(gymRepositoryProvider).confirm(booking.id);
      refreshGymData(ref);
      if (context.mounted) showMessage(context, 'Đã xác nhận lịch tập');
    } catch (error) {
      if (context.mounted) {
        showMessage(context, friendlyError(error), error: true);
      }
    }
  }

  Future<void> _reasonAction(
    BuildContext context,
    WidgetRef ref,
    bool cancel,
  ) async {
    final reason = await showDialog<String>(
      context: context,
      builder: (_) => _BookingReasonDialog(cancel: cancel),
    );
    if (reason == null || !context.mounted) return;
    try {
      final repo = ref.read(gymRepositoryProvider);
      if (cancel) {
        await repo.cancelTrainer(booking.id, reason);
      } else {
        await repo.reject(booking.id, reason);
      }
      refreshGymData(ref);
      if (context.mounted) {
        showMessage(
          context,
          cancel ? 'Đã hủy lịch và khóa khung giờ' : 'Đã từ chối yêu cầu',
        );
      }
    } catch (error) {
      if (context.mounted) {
        showMessage(context, friendlyError(error), error: true);
      }
    }
  }

  Future<void> _complete(BuildContext context, WidgetRef ref) async {
    final accepted = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Hoàn thành buổi tập'),
        content: const Text(
          'Xác nhận hội viên đã tập xong? Hệ thống sẽ trừ 1 lượt PT.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Chưa'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Xác nhận'),
          ),
        ],
      ),
    );
    if (accepted != true || !context.mounted) return;
    try {
      await ref.read(gymRepositoryProvider).complete(booking.id);
      refreshGymData(ref);
      if (context.mounted) {
        showMessage(context, 'Đã hoàn thành buổi tập và trừ 1 lượt PT');
        await Navigator.push(
          context,
          MaterialPageRoute(
            builder: (_) => TrainerWorkoutEditorPage(booking: booking),
          ),
        );
      }
    } catch (error) {
      if (context.mounted) {
        showMessage(context, friendlyError(error), error: true);
      }
    }
  }

  void _showMember(BuildContext context) => showModalBottomSheet<void>(
    context: context,
    showDragHandle: true,
    builder: (_) => SafeArea(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 8, 20, 24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            AvatarImage(
              name: booking.memberName,
              url: booking.memberAvatarUrl,
              radius: 39,
            ),
            const SizedBox(height: 10),
            Text(
              booking.memberName,
              style: const TextStyle(fontSize: 19, fontWeight: FontWeight.w800),
            ),
            const SizedBox(height: 16),
            ListTile(
              leading: const Icon(
                Icons.phone_outlined,
                color: AppTheme.primary,
              ),
              title: const Text('Số điện thoại'),
              subtitle: Text(booking.memberPhone),
            ),
            ListTile(
              leading: const Icon(
                Icons.email_outlined,
                color: AppTheme.primary,
              ),
              title: const Text('Email'),
              subtitle: Text(booking.memberEmail),
            ),
            ListTile(
              leading: const Icon(
                Icons.flag_outlined,
                color: AppTheme.primary,
              ),
              title: const Text('Mục tiêu tập luyện'),
              subtitle: Text(
                (booking.memberNotes != null && booking.memberNotes!.trim().isNotEmpty)
                    ? booking.memberNotes!
                    : 'Chưa có ghi chú riêng',
              ),
            ),
          ],
        ),
      ),
    ),
  );
}

class _BookingReasonDialog extends StatefulWidget {
  const _BookingReasonDialog({required this.cancel});

  final bool cancel;

  @override
  State<_BookingReasonDialog> createState() => _BookingReasonDialogState();
}

class _BookingReasonDialogState extends State<_BookingReasonDialog> {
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
    title: Text(widget.cancel ? 'Hủy lịch đã xác nhận' : 'Từ chối yêu cầu'),
    content: Form(
      key: _formKey,
      child: TextFormField(
        controller: _controller,
        autofocus: true,
        maxLines: 3,
        maxLength: 500,
        textInputAction: TextInputAction.done,
        onFieldSubmitted: (_) => _submit(),
        validator: (value) => value == null || value.trim().isEmpty
            ? 'Vui lòng nhập lý do'
            : null,
        decoration: const InputDecoration(
          labelText: 'Lý do bắt buộc',
          border: OutlineInputBorder(),
        ),
      ),
    ),
    actions: [
      TextButton(
        onPressed: () => Navigator.of(context).pop(),
        child: const Text('Quay lại'),
      ),
      FilledButton(
        onPressed: _submit,
        child: Text(widget.cancel ? 'Hủy lịch' : 'Từ chối'),
      ),
    ],
  );
}
