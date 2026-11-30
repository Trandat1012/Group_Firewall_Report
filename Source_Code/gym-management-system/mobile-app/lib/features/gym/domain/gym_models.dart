enum BookingStatus {
  pending,
  confirmed,
  rejected,
  cancelledByMember,
  cancelledByTrainer,
  expired,
  completed;

  static BookingStatus fromJson(String value) => switch (value) {
    'PENDING' => pending,
    'CONFIRMED' => confirmed,
    'REJECTED' => rejected,
    'CANCELLED_BY_MEMBER' => cancelledByMember,
    'CANCELLED_BY_TRAINER' => cancelledByTrainer,
    'CANCELLED' => cancelledByMember,
    'EXPIRED' => expired,
    'COMPLETED' => completed,
    _ => pending,
  };
}

class TrainerInfo {
  const TrainerInfo({
    required this.id,
    required this.fullName,
    required this.phone,
    required this.email,
    required this.employeeCode,
    required this.hireDate,
    required this.specialization,
    required this.experienceYears,
    required this.certificate,
    required this.biography,
    required this.avatarUrl,
    required this.averageRating,
    required this.reviewCount,
  });

  final String id;
  final String fullName;
  final String phone;
  final String email;
  final String employeeCode;
  final DateTime? hireDate;
  final String specialization;
  final int experienceYears;
  final String certificate;
  final String biography;
  final String? avatarUrl;
  final double averageRating;
  final int reviewCount;

  factory TrainerInfo.fromJson(Map<String, dynamic> json) => TrainerInfo(
    id: json['id'] as String,
    fullName: (json['fullName'] as String?) ?? 'Huấn luyện viên',
    phone: (json['phone'] as String?) ?? '',
    email: (json['email'] as String?) ?? '',
    employeeCode: (json['employeeCode'] as String?) ?? '',
    hireDate: DateTime.tryParse((json['hireDate'] as String?) ?? ''),
    specialization: (json['specialization'] as String?) ?? '',
    experienceYears: (json['experienceYears'] as num?)?.toInt() ?? 0,
    certificate: (json['certificate'] as String?) ?? '',
    biography: (json['biography'] as String?) ?? '',
    avatarUrl: json['avatarUrl'] as String?,
    averageRating: (json['averageRating'] as num?)?.toDouble() ?? 0,
    reviewCount: (json['reviewCount'] as num?)?.toInt() ?? 0,
  );
}

class AvailabilitySlot {
  const AvailabilitySlot({
    required this.id,
    required this.trainerId,
    required this.startAt,
    required this.endAt,
    required this.status,
  });
  final String id;
  final String trainerId;
  final DateTime startAt;
  final DateTime endAt;
  final String status;

  factory AvailabilitySlot.fromJson(Map<String, dynamic> json) =>
      AvailabilitySlot(
        id: json['id'] as String,
        trainerId: json['trainerId'] as String,
        startAt: DateTime.parse(json['startAt'] as String).toLocal(),
        endAt: DateTime.parse(json['endAt'] as String).toLocal(),
        status: json['status'] as String,
      );
}

class PtBooking {
  const PtBooking({
    required this.id,
    required this.memberId,
    required this.memberName,
    required this.memberPhone,
    required this.memberEmail,
    required this.memberAvatarUrl,
    required this.trainerId,
    required this.trainerName,
    required this.trainerAvatarUrl,
    required this.availabilityId,
    required this.startAt,
    required this.endAt,
    required this.status,
    required this.rejectionReason,
    required this.cancelReason,
    required this.ratingStars,
    required this.reviewComment,
    required this.remainingPtSessions,
    this.memberNotes,
  });
  final String id;
  final String memberId;
  final String memberName;
  final String memberPhone;
  final String memberEmail;
  final String? memberAvatarUrl;
  final String trainerId;
  final String trainerName;
  final String? trainerAvatarUrl;
  final String availabilityId;
  final DateTime startAt;
  final DateTime endAt;
  final BookingStatus status;
  final String? rejectionReason;
  final String? cancelReason;
  final int? ratingStars;
  final String? reviewComment;
  final int? remainingPtSessions;
  final String? memberNotes;

  factory PtBooking.fromJson(Map<String, dynamic> json) => PtBooking(
    id: json['id'] as String,
    memberId: json['memberId'] as String,
    memberName: (json['memberName'] as String?) ?? 'Hội viên',
    memberPhone: (json['memberPhone'] as String?) ?? '',
    memberEmail: (json['memberEmail'] as String?) ?? '',
    memberAvatarUrl: json['memberAvatarUrl'] as String?,
    trainerId: json['trainerId'] as String,
    trainerName: (json['trainerName'] as String?) ?? 'Huấn luyện viên',
    trainerAvatarUrl: json['trainerAvatarUrl'] as String?,
    availabilityId: json['availabilityId'] as String,
    startAt: DateTime.parse(json['scheduledStartAt'] as String).toLocal(),
    endAt: DateTime.parse(json['scheduledEndAt'] as String).toLocal(),
    status: BookingStatus.fromJson(json['status'] as String),
    rejectionReason: json['rejectionReason'] as String?,
    cancelReason: json['cancelReason'] as String?,
    ratingStars: (json['ratingStars'] as num?)?.toInt(),
    reviewComment: json['reviewComment'] as String?,
    remainingPtSessions: (json['remainingPtSessions'] as num?)?.toInt(),
    memberNotes: json['memberNotes'] as String?,
  );
}

class AppNotification {
  const AppNotification({
    required this.id,
    required this.title,
    required this.content,
    required this.read,
    required this.createdAt,
    required this.referenceId,
  });
  final String id;
  final String title;
  final String content;
  final bool read;
  final DateTime createdAt;
  final String? referenceId;

  factory AppNotification.fromJson(Map<String, dynamic> json) {
    final originalTitle = json['title'] as String;
    final title = originalTitle == 'Yêu cầu đặt lịch mới'
        ? 'Yêu cầu đặt lịch PT mới'
        : originalTitle;
    var content = _formatLegacyNotificationContent(json['content'] as String);
    if (originalTitle == 'Yêu cầu đặt lịch mới' &&
        !content.contains('Vui lòng xác nhận')) {
      content =
          '${content.replaceFirst(RegExp(r'[.]$'), '')}. '
          'Vui lòng xác nhận hoặc từ chối yêu cầu.';
    }
    return AppNotification(
      id: json['id'] as String,
      title: title,
      content: content,
      read: json['read'] as bool? ?? false,
      createdAt: DateTime.parse(json['createdAt'] as String).toLocal(),
      referenceId: json['referenceId'] as String?,
    );
  }
}

class WorkoutExerciseLog {
  const WorkoutExerciseLog({
    required this.id,
    required this.exerciseName,
    required this.muscleGroup,
    required this.sets,
    required this.reps,
  });

  final String id;
  final String exerciseName;
  final String muscleGroup;
  final int sets;
  final int reps;

  factory WorkoutExerciseLog.fromJson(Map<String, dynamic> json) =>
      WorkoutExerciseLog(
        id: json['id']?.toString() ?? '',
        exerciseName: json['exerciseName'] as String,
        muscleGroup: json['muscleGroup'] as String,
        sets: (json['sets'] as num).toInt(),
        reps: (json['reps'] as num).toInt(),
      );
}

class WorkoutLog {
  const WorkoutLog({
    required this.bookingId,
    required this.startAt,
    required this.endAt,
    required this.trainerName,
    required this.memberName,
    required this.exercises,
  });

  final String bookingId;
  final DateTime startAt;
  final DateTime endAt;
  final String trainerName;
  final String memberName;
  final List<WorkoutExerciseLog> exercises;

  factory WorkoutLog.fromJson(Map<String, dynamic> json) => WorkoutLog(
    bookingId: json['bookingId'] as String,
    startAt: DateTime.parse(json['scheduledStartAt'] as String).toLocal(),
    endAt: DateTime.parse(json['scheduledEndAt'] as String).toLocal(),
    trainerName: (json['trainerName'] as String?) ?? 'Huấn luyện viên',
    memberName: (json['memberName'] as String?) ?? 'Hội viên',
    exercises: ((json['exercises'] as List?) ?? const [])
        .map(
          (item) => WorkoutExerciseLog.fromJson(
            Map<String, dynamic>.from(item as Map),
          ),
        )
        .toList(),
  );
}

String _formatLegacyNotificationContent(String content) =>
    content.replaceAllMapped(
      RegExp(r'\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z'),
      (match) {
        final value = DateTime.tryParse(match.group(0)!);
        return value == null
            ? match.group(0)!
            : formatDateTime(value.toLocal());
      },
    );

String twoDigits(int value) => value.toString().padLeft(2, '0');
String formatDate(DateTime value) =>
    '${twoDigits(value.day)}/${twoDigits(value.month)}/${value.year}';
String formatTime(DateTime value) =>
    '${twoDigits(value.hour)}:${twoDigits(value.minute)}';
String formatDateTime(DateTime value) =>
    '${formatTime(value)} • ${formatDate(value)}';

String bookingStatusLabel(BookingStatus status) => switch (status) {
  BookingStatus.pending => 'CHỜ XÁC NHẬN',
  BookingStatus.confirmed => 'ĐÃ XÁC NHẬN',
  BookingStatus.rejected => 'ĐÃ TỪ CHỐI',
  BookingStatus.cancelledByMember => 'MEMBER ĐÃ HỦY',
  BookingStatus.cancelledByTrainer => 'PT ĐÃ HỦY',
  BookingStatus.expired => 'ĐÃ HẾT HẠN',
  BookingStatus.completed => 'ĐÃ HOÀN THÀNH',
};
