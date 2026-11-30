import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../gym/domain/gym_models.dart';
import '../../../gym/presentation/providers/gym_providers.dart';
import '../../../gym/presentation/widgets/gym_widgets.dart';
import '../providers/workout_history_provider.dart';

class WorkoutHistoryPage extends ConsumerStatefulWidget {
  const WorkoutHistoryPage({super.key});

  @override
  ConsumerState<WorkoutHistoryPage> createState() => _WorkoutHistoryPageState();
}

class _WorkoutHistoryPageState extends ConsumerState<WorkoutHistoryPage> {
  int tab = 0;

  @override
  Widget build(BuildContext context) {
    final workouts = ref.watch(memberWorkoutHistoryProvider);
    final checkIns = ref.watch(workoutHistoryProvider);

    return Scaffold(
      backgroundColor: const Color(0xFFF7F8FC),
      appBar: AppBar(
        title: const Text('Lịch sử tập luyện'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
            child: SizedBox(
              width: double.infinity,
              child: SegmentedButton<int>(
                segments: const [
                  ButtonSegment(
                    value: 0,
                    icon: Icon(Icons.fitness_center_rounded, size: 17),
                    label: Text('Buổi tập PT'),
                  ),
                  ButtonSegment(
                    value: 1,
                    icon: Icon(Icons.login_rounded, size: 17),
                    label: Text('Check-in/Out'),
                  ),
                ],
                selected: {tab},
                showSelectedIcon: false,
                onSelectionChanged: (value) =>
                    setState(() => tab = value.first),
              ),
            ),
          ),
          Expanded(
            child: tab == 0
                ? _WorkoutSessions(
                    value: workouts,
                    onRefresh: () =>
                        ref.refresh(memberWorkoutHistoryProvider.future),
                  )
                : _CheckInSessions(
                    value: checkIns,
                    onRefresh: () => ref.refresh(workoutHistoryProvider.future),
                  ),
          ),
        ],
      ),
    );
  }
}

class _WorkoutSessions extends StatelessWidget {
  const _WorkoutSessions({required this.value, required this.onRefresh});

  final AsyncValue<List<WorkoutLog>> value;
  final Future<void> Function() onRefresh;

  @override
  Widget build(BuildContext context) => value.when(
    loading: () => const LoadingOrError(),
    error: (error, _) => LoadingOrError(error: error),
    data: (items) => RefreshIndicator(
      onRefresh: onRefresh,
      child: items.isEmpty
          ? ListView(
              physics: const AlwaysScrollableScrollPhysics(),
              children: const [
                SizedBox(height: 150),
                EmptyState(
                  icon: Icons.fitness_center_rounded,
                  message: 'Chưa có buổi tập PT đã hoàn thành',
                ),
              ],
            )
          : ListView.builder(
              physics: const AlwaysScrollableScrollPhysics(),
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 28),
              itemCount: items.length,
              itemBuilder: (context, index) =>
                  _WorkoutSessionCard(log: items[index]),
            ),
    ),
  );
}

class _WorkoutSessionCard extends StatelessWidget {
  const _WorkoutSessionCard({required this.log});

  final WorkoutLog log;

  @override
  Widget build(BuildContext context) {
    final groups = log.exercises.map((item) => item.muscleGroup).toSet();
    return Container(
      margin: const EdgeInsets.only(bottom: 12),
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
          onTap: () => showModalBottomSheet<void>(
            context: context,
            isScrollControlled: true,
            showDragHandle: true,
            builder: (_) => _WorkoutDetailSheet(log: log),
          ),
          borderRadius: BorderRadius.circular(20),
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Row(
              children: [
                _DateTile(date: log.startAt),
                const SizedBox(width: 13),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '${formatTime(log.startAt)} – ${formatTime(log.endAt)}',
                        style: const TextStyle(
                          fontSize: 15,
                          fontWeight: FontWeight.w900,
                          color: Color(0xFF202638),
                        ),
                      ),
                      const SizedBox(height: 5),
                      Text(
                        'PT ${log.trainerName}',
                        style: const TextStyle(
                          fontSize: 11,
                          color: Color(0xFF64748B),
                        ),
                      ),
                      const SizedBox(height: 7),
                      Text(
                        log.exercises.isEmpty
                            ? 'Chưa cập nhật nội dung buổi tập'
                            : '${log.exercises.length} bài · ${groups.join(', ')}',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(
                          fontSize: 11,
                          color: log.exercises.isEmpty
                              ? const Color(0xFF9AA1B2)
                              : AppTheme.primary,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ],
                  ),
                ),
                const Icon(
                  Icons.chevron_right_rounded,
                  color: Color(0xFF9AA1B2),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _WorkoutDetailSheet extends StatelessWidget {
  const _WorkoutDetailSheet({required this.log});

  final WorkoutLog log;

  @override
  Widget build(BuildContext context) => SafeArea(
    child: DraggableScrollableSheet(
      expand: false,
      initialChildSize: .72,
      minChildSize: .45,
      maxChildSize: .92,
      builder: (context, controller) => ListView(
        controller: controller,
        padding: const EdgeInsets.fromLTRB(18, 4, 18, 24),
        children: [
          const Text(
            'Nội dung buổi tập',
            style: TextStyle(
              fontSize: 21,
              fontWeight: FontWeight.w900,
              color: Color(0xFF202638),
            ),
          ),
          const SizedBox(height: 5),
          Text(
            '${formatDate(log.startAt)} · ${formatTime(log.startAt)} – ${formatTime(log.endAt)} · PT ${log.trainerName}',
            style: const TextStyle(fontSize: 12, color: Color(0xFF64748B)),
          ),
          const SizedBox(height: 18),
          if (log.exercises.isEmpty)
            const EmptyState(
              icon: Icons.edit_note_rounded,
              message: 'PT chưa cập nhật bài tập cho buổi này',
            )
          else
            ...List.generate(
              log.exercises.length,
              (index) => _ExerciseHistoryTile(
                index: index,
                exercise: log.exercises[index],
              ),
            ),
        ],
      ),
    ),
  );
}

class _ExerciseHistoryTile extends StatelessWidget {
  const _ExerciseHistoryTile({required this.index, required this.exercise});

  final int index;
  final WorkoutExerciseLog exercise;

  @override
  Widget build(BuildContext context) => Container(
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
            color: const Color(0xFFEAF0FF),
            borderRadius: BorderRadius.circular(11),
          ),
          child: Text(
            '${index + 1}',
            style: const TextStyle(
              color: AppTheme.primary,
              fontWeight: FontWeight.w900,
            ),
          ),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                exercise.exerciseName,
                style: const TextStyle(
                  fontSize: 14,
                  fontWeight: FontWeight.w900,
                ),
              ),
              const SizedBox(height: 3),
              Text(
                exercise.muscleGroup,
                style: const TextStyle(fontSize: 11, color: Color(0xFF64748B)),
              ),
            ],
          ),
        ),
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(12),
          ),
          child: Text(
            '${exercise.sets} set × ${exercise.reps} rep',
            style: const TextStyle(
              color: AppTheme.primary,
              fontSize: 11,
              fontWeight: FontWeight.w900,
            ),
          ),
        ),
      ],
    ),
  );
}

class _CheckInSessions extends StatelessWidget {
  const _CheckInSessions({required this.value, required this.onRefresh});

  final AsyncValue<List<Map<String, dynamic>>> value;
  final Future<void> Function() onRefresh;

  @override
  Widget build(BuildContext context) => value.when(
    loading: () => const LoadingOrError(),
    error: (error, _) => LoadingOrError(error: error),
    data: (records) {
      final sorted = List<Map<String, dynamic>>.from(records)
        ..sort(
          (a, b) =>
              DateTime.parse(b['checkInTime'] as String)
                  .compareTo(DateTime.parse(a['checkInTime'] as String)),
        );
      return RefreshIndicator(
        onRefresh: onRefresh,
        child: sorted.isEmpty
            ? ListView(
                physics: const AlwaysScrollableScrollPhysics(),
                children: const [
                  SizedBox(height: 150),
                  EmptyState(
                    icon: Icons.login_rounded,
                    message: 'Chưa có lịch sử check-in',
                  ),
                ],
              )
            : ListView.builder(
                physics: const AlwaysScrollableScrollPhysics(),
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 28),
                itemCount: sorted.length,
                itemBuilder: (context, index) =>
                    _CheckInCard(record: sorted[index]),
              ),
      );
    },
  );
}

class _CheckInCard extends StatelessWidget {
  const _CheckInCard({required this.record});

  final Map<String, dynamic> record;

  @override
  Widget build(BuildContext context) {
    final checkIn = DateTime.parse(record['checkInTime'] as String).toLocal();
    final checkOut = record['checkOutTime'] == null
        ? null
        : DateTime.parse(record['checkOutTime'] as String).toLocal();
    final duration = checkOut?.difference(checkIn);
    final durationText = duration == null
        ? 'Đang tập'
        : duration.inHours > 0
        ? '${duration.inHours} giờ ${duration.inMinutes.remainder(60)} phút'
        : '${duration.inMinutes} phút';

    return Container(
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: const Color(0xFFE8ECF4)),
      ),
      child: Row(
        children: [
          _DateTile(date: checkIn),
          const SizedBox(width: 13),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  '${DateFormat('HH:mm').format(checkIn)} → ${checkOut == null ? '--:--' : DateFormat('HH:mm').format(checkOut)}',
                  style: const TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w900,
                  ),
                ),
                const SizedBox(height: 5),
                Text(
                  durationText,
                  style: TextStyle(
                    fontSize: 11,
                    color: checkOut == null
                        ? const Color(0xFF159A63)
                        : const Color(0xFF64748B),
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ],
            ),
          ),
          Icon(
            checkOut == null ? Icons.login_rounded : Icons.logout_rounded,
            color: checkOut == null
                ? const Color(0xFF159A63)
                : AppTheme.primary,
          ),
        ],
      ),
    );
  }
}

class _DateTile extends StatelessWidget {
  const _DateTile({required this.date});

  final DateTime date;

  @override
  Widget build(BuildContext context) => Container(
    width: 48,
    height: 54,
    decoration: BoxDecoration(
      color: const Color(0xFFEAF0FF),
      borderRadius: BorderRadius.circular(14),
    ),
    child: Column(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        Text(
          date.day.toString().padLeft(2, '0'),
          style: const TextStyle(
            color: AppTheme.primary,
            fontSize: 18,
            fontWeight: FontWeight.w900,
          ),
        ),
        Text(
          'TH ${date.month.toString().padLeft(2, '0')}',
          style: const TextStyle(
            color: Color(0xFF64748B),
            fontSize: 9,
            fontWeight: FontWeight.w700,
          ),
        ),
      ],
    ),
  );
}
