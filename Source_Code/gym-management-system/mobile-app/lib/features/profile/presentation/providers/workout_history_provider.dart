import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'profile_provider.dart';

final workoutHistoryProvider = FutureProvider.autoDispose<List<Map<String, dynamic>>>((ref) async {
  final repository = ref.watch(profileRepositoryProvider);
  return repository.getWorkoutHistory();
});
