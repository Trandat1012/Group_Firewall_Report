import '../../auth/data/auth_remote_data_source.dart';
import '../domain/gym_models.dart';

class GymRepository {
  const GymRepository(this._api);
  final AuthRemoteDataSource _api;

  Future<List<TrainerInfo>> trainers() async =>
      _list(await _api.get('/api/v1/trainers'), TrainerInfo.fromJson);

  Future<TrainerInfo> trainerProfile() async => TrainerInfo.fromJson(
    Map<String, dynamic>.from(
      await _api.get('/api/v1/trainers/me/profile') as Map,
    ),
  );

  Future<List<AvailabilitySlot>> trainerAvailability(String trainerId) async =>
      _list(
        await _api.get('/api/v1/trainers/$trainerId/availability'),
        AvailabilitySlot.fromJson,
      );

  Future<List<AvailabilitySlot>> myAvailability() async => _list(
    await _api.get('/api/v1/trainers/me/availability'),
    AvailabilitySlot.fromJson,
  );

  Future<void> createRecurringAvailability({
    required DateTime startDate,
    required DateTime endDate,
    required List<int> weekdays,
    required int startHour,
    required int startMinute,
    required int endHour,
    required int endMinute,
  }) async {
    const names = [
      '',
      'MONDAY',
      'TUESDAY',
      'WEDNESDAY',
      'THURSDAY',
      'FRIDAY',
      'SATURDAY',
      'SUNDAY',
    ];
    await _api.post(
      '/api/v1/trainers/me/availability/recurring',
      data: {
        'startDate': _apiDate(startDate),
        'endDate': _apiDate(endDate),
        'daysOfWeek': weekdays.map((day) => names[day]).toList(),
        'startTime': '${twoDigits(startHour)}:${twoDigits(startMinute)}:00',
        'endTime': '${twoDigits(endHour)}:${twoDigits(endMinute)}:00',
      },
    );
  }

  Future<void> updateSlot(String id, DateTime startAt) => _api.put(
    '/api/v1/trainers/me/availability/$id',
    data: {'startAt': startAt.toUtc().toIso8601String()},
  );
  Future<void> deleteSlot(String id) =>
      _api.delete('/api/v1/trainers/me/availability/$id');
  Future<void> blockSlot(String id) =>
      _api.patch('/api/v1/trainers/me/availability/$id/block');
  Future<void> reopenSlot(String id) =>
      _api.patch('/api/v1/trainers/me/availability/$id/reopen');

  Future<void> book(String availabilityId, {String? notes}) =>
      _api.post('/api/v1/bookings', data: {
        'availabilityId': availabilityId,
        if (notes != null && notes.trim().isNotEmpty) 'notes': notes.trim(),
      });

  Future<List<PtBooking>> memberBookings() async =>
      _list(await _api.get('/api/v1/bookings/me'), PtBooking.fromJson);

  Future<List<PtBooking>> trainerBookings() async =>
      _list(await _api.get('/api/v1/bookings/trainer'), PtBooking.fromJson);

  Future<void> confirm(String id) => _api.patch('/api/v1/bookings/$id/confirm');
  Future<void> reject(String id, String reason) =>
      _reasonAction(id, 'reject', reason);
  Future<void> cancelMember(String id, String reason) =>
      _reasonAction(id, 'cancel', reason);
  Future<void> cancelTrainer(String id, String reason) =>
      _reasonAction(id, 'trainer-cancel', reason);
  Future<void> complete(String id) =>
      _api.patch('/api/v1/bookings/$id/complete');

  Future<void> review(String id, int stars, String comment) async {
    final data = {
      'ratingStars': stars,
      'comment': comment.trim().isEmpty ? null : comment.trim(),
    };
    await _api.post('/api/v1/bookings/$id/review', data: data);
  }

  Future<List<AppNotification>> notifications() async =>
      _list(await _api.get('/api/v1/notifications'), AppNotification.fromJson);

  Future<void> markNotificationRead(String id) =>
      _api.patch('/api/v1/notifications/$id/read');

  Future<void> markAllNotificationsRead() =>
      _api.patch('/api/v1/notifications/read-all');

  Future<void> addMemberMeasurement(
    String memberId,
    Map<String, dynamic> measurement,
  ) => _api.post('/api/v1/members/$memberId/measurements', data: measurement);

  Future<List<WorkoutLog>> memberWorkoutHistory() async => _list(
    await _api.get('/api/v1/bookings/me/workout-history'),
    WorkoutLog.fromJson,
  );

  Future<WorkoutLog> workout(String bookingId) async => WorkoutLog.fromJson(
    Map<String, dynamic>.from(
      await _api.get('/api/v1/bookings/$bookingId/workout') as Map,
    ),
  );

  Future<WorkoutLog> saveWorkout(
    String bookingId,
    List<Map<String, dynamic>> exercises,
  ) async => WorkoutLog.fromJson(
    Map<String, dynamic>.from(
      await _api.put(
        '/api/v1/bookings/$bookingId/workout',
        data: {'exercises': exercises},
      ) as Map,
    ),
  );

  Future<void> _reasonAction(String id, String action, String reason) => _api
      .patch('/api/v1/bookings/$id/$action', data: {'reason': reason.trim()});

  static List<T> _list<T>(
    dynamic data,
    T Function(Map<String, dynamic>) parser,
  ) => (data as List)
      .map((item) => parser(Map<String, dynamic>.from(item as Map)))
      .toList();

  static String _apiDate(DateTime value) =>
      '${value.year}-${twoDigits(value.month)}-${twoDigits(value.day)}';
}
