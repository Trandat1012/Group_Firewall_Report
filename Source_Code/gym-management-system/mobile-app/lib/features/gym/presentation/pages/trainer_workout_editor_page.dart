import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../domain/gym_models.dart';
import '../providers/gym_providers.dart';
import '../widgets/gym_widgets.dart';

class TrainerWorkoutEditorPage extends ConsumerStatefulWidget {
  const TrainerWorkoutEditorPage({required this.booking, super.key});

  final PtBooking booking;

  @override
  ConsumerState<TrainerWorkoutEditorPage> createState() =>
      _TrainerWorkoutEditorPageState();
}

class _TrainerWorkoutEditorPageState
    extends ConsumerState<TrainerWorkoutEditorPage> {
  static const muscleGroups = [
    'Ngực',
    'Lưng',
    'Vai',
    'Tay trước',
    'Tay sau',
    'Chân',
    'Mông',
    'Bụng',
    'Toàn thân',
  ];

  final formKey = GlobalKey<FormState>();
  final exercises = <_ExerciseDraft>[];
  bool loading = true;
  bool saving = false;
  String? loadError;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final log = await ref
          .read(gymRepositoryProvider)
          .workout(widget.booking.id);
      for (final item in log.exercises) {
        exercises.add(
          _ExerciseDraft(
            name: item.exerciseName,
            muscleGroup: item.muscleGroup,
            sets: item.sets,
            reps: item.reps,
          ),
        );
      }
      if (exercises.isEmpty) exercises.add(_ExerciseDraft());
    } catch (error) {
      loadError = friendlyError(error);
    } finally {
      if (mounted) setState(() => loading = false);
    }
  }

  @override
  void dispose() {
    for (final exercise in exercises) {
      exercise.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    if (!formKey.currentState!.validate()) return;
    setState(() => saving = true);
    try {
      await ref
          .read(gymRepositoryProvider)
          .saveWorkout(
            widget.booking.id,
            exercises
                .map(
                  (item) => {
                    'exerciseName': item.name.text.trim(),
                    'muscleGroup': item.muscleGroup,
                    'sets': int.parse(item.sets.text),
                    'reps': int.parse(item.reps.text),
                  },
                )
                .toList(),
          );
      ref.invalidate(workoutLogProvider(widget.booking.id));
      ref.invalidate(memberWorkoutHistoryProvider);
      if (mounted) {
        showMessage(context, 'Đã lưu nội dung buổi tập');
        Navigator.pop(context, true);
      }
    } catch (error) {
      if (mounted) showMessage(context, friendlyError(error), error: true);
    } finally {
      if (mounted) setState(() => saving = false);
    }
  }

  void _addExercise() => setState(() => exercises.add(_ExerciseDraft()));

  void _removeExercise(int index) {
    if (exercises.length == 1) return;
    final removed = exercises.removeAt(index);
    removed.dispose();
    setState(() {});
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: const Color(0xFFF7F8FC),
    appBar: AppBar(
      title: const Text('Nội dung buổi tập'),
      backgroundColor: Colors.white,
      surfaceTintColor: Colors.transparent,
    ),
    body: loading
        ? const LoadingOrError()
        : loadError != null
        ? LoadingOrError(error: loadError, onRetry: _load)
        : Form(
            key: formKey,
            child: ListView(
              padding: const EdgeInsets.fromLTRB(16, 16, 16, 120),
              children: [
                _SessionHeader(booking: widget.booking),
                const SizedBox(height: 20),
                Row(
                  children: [
                    const Expanded(
                      child: Text(
                        'Bài tập trong buổi',
                        style: TextStyle(
                          fontSize: 18,
                          fontWeight: FontWeight.w900,
                          color: Color(0xFF202638),
                        ),
                      ),
                    ),
                    TextButton.icon(
                      onPressed: _addExercise,
                      icon: const Icon(Icons.add_rounded),
                      label: const Text('Thêm bài'),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                ...List.generate(
                  exercises.length,
                  (index) => _ExerciseCard(
                    index: index,
                    draft: exercises[index],
                    muscleGroups: muscleGroups,
                    canRemove: exercises.length > 1,
                    onRemove: () => _removeExercise(index),
                  ),
                ),
              ],
            ),
          ),
    bottomNavigationBar: loading || loadError != null
        ? null
        : SafeArea(
            minimum: const EdgeInsets.fromLTRB(16, 8, 16, 14),
            child: FilledButton.icon(
              onPressed: saving ? null : _save,
              icon: saving
                  ? const SizedBox(
                      width: 18,
                      height: 18,
                      child: CircularProgressIndicator(
                        strokeWidth: 2,
                        color: Colors.white,
                      ),
                    )
                  : const Icon(Icons.save_outlined),
              label: Text(saving ? 'Đang lưu...' : 'Lưu buổi tập'),
              style: FilledButton.styleFrom(
                backgroundColor: AppTheme.primary,
                padding: const EdgeInsets.symmetric(vertical: 15),
              ),
            ),
          ),
  );
}

class _SessionHeader extends StatelessWidget {
  const _SessionHeader({required this.booking});

  final PtBooking booking;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.all(18),
    decoration: BoxDecoration(
      borderRadius: BorderRadius.circular(20),
      gradient: const LinearGradient(
        colors: [Color(0xFF1768F7), Color(0xFF4338CA)],
      ),
    ),
    child: Row(
      children: [
        AvatarImage(
          name: booking.memberName,
          url: booking.memberAvatarUrl,
          radius: 29,
        ),
        const SizedBox(width: 13),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                booking.memberName,
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 17,
                  fontWeight: FontWeight.w900,
                ),
              ),
              const SizedBox(height: 5),
              Text(
                '${formatDate(booking.startAt)} · ${formatTime(booking.startAt)} – ${formatTime(booking.endAt)}',
                style: const TextStyle(color: Color(0xFFDCE8FF), fontSize: 11),
              ),
            ],
          ),
        ),
      ],
    ),
  );
}

class _ExerciseCard extends StatelessWidget {
  const _ExerciseCard({
    required this.index,
    required this.draft,
    required this.muscleGroups,
    required this.canRemove,
    required this.onRemove,
  });

  final int index;
  final _ExerciseDraft draft;
  final List<String> muscleGroups;
  final bool canRemove;
  final VoidCallback onRemove;

  @override
  Widget build(BuildContext context) => Container(
    margin: const EdgeInsets.only(bottom: 12),
    padding: const EdgeInsets.all(16),
    decoration: BoxDecoration(
      color: Colors.white,
      borderRadius: BorderRadius.circular(18),
      border: Border.all(color: const Color(0xFFE8ECF4)),
    ),
    child: Column(
      children: [
        Row(
          children: [
            Container(
              width: 32,
              height: 32,
              alignment: Alignment.center,
              decoration: BoxDecoration(
                color: const Color(0xFFEAF0FF),
                borderRadius: BorderRadius.circular(10),
              ),
              child: Text(
                '${index + 1}',
                style: const TextStyle(
                  color: AppTheme.primary,
                  fontWeight: FontWeight.w900,
                ),
              ),
            ),
            const SizedBox(width: 10),
            const Expanded(
              child: Text(
                'Bài tập',
                style: TextStyle(fontWeight: FontWeight.w900),
              ),
            ),
            if (canRemove)
              IconButton(
                tooltip: 'Xóa bài tập',
                onPressed: onRemove,
                icon: const Icon(Icons.delete_outline_rounded),
              ),
          ],
        ),
        const SizedBox(height: 10),
        TextFormField(
          controller: draft.name,
          textCapitalization: TextCapitalization.sentences,
          decoration: const InputDecoration(
            labelText: 'Tên bài tập',
            hintText: 'Ví dụ: Bench Press',
            border: OutlineInputBorder(),
          ),
          validator: (value) => value == null || value.trim().isEmpty
              ? 'Vui lòng nhập tên bài tập'
              : null,
        ),
        const SizedBox(height: 12),
        DropdownButtonFormField<String>(
          initialValue: muscleGroups.contains(draft.muscleGroup)
              ? draft.muscleGroup
              : muscleGroups.first,
          decoration: const InputDecoration(
            labelText: 'Nhóm cơ',
            border: OutlineInputBorder(),
          ),
          items: muscleGroups
              .map(
                (group) => DropdownMenuItem(value: group, child: Text(group)),
              )
              .toList(),
          onChanged: (value) => draft.muscleGroup = value ?? muscleGroups.first,
        ),
        const SizedBox(height: 12),
        Row(
          children: [
            Expanded(
              child: _NumberField(
                controller: draft.sets,
                label: 'Số set',
                max: 30,
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _NumberField(
                controller: draft.reps,
                label: 'Số rep',
                max: 200,
              ),
            ),
          ],
        ),
      ],
    ),
  );
}

class _NumberField extends StatelessWidget {
  const _NumberField({
    required this.controller,
    required this.label,
    required this.max,
  });

  final TextEditingController controller;
  final String label;
  final int max;

  @override
  Widget build(BuildContext context) => TextFormField(
    controller: controller,
    keyboardType: TextInputType.number,
    decoration: InputDecoration(
      labelText: label,
      border: const OutlineInputBorder(),
    ),
    validator: (value) {
      final number = int.tryParse(value ?? '');
      if (number == null || number < 1 || number > max) {
        return 'Từ 1 đến $max';
      }
      return null;
    },
  );
}

class _ExerciseDraft {
  _ExerciseDraft({
    String name = '',
    this.muscleGroup = 'Ngực',
    int sets = 3,
    int reps = 12,
  }) : name = TextEditingController(text: name),
       sets = TextEditingController(text: '$sets'),
       reps = TextEditingController(text: '$reps');

  final TextEditingController name;
  final TextEditingController sets;
  final TextEditingController reps;
  String muscleGroup;

  void dispose() {
    name.dispose();
    sets.dispose();
    reps.dispose();
  }
}
