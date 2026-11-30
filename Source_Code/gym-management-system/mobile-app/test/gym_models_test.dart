import 'package:flutter_test/flutter_test.dart';
import 'package:gym_mobile/features/gym/domain/gym_models.dart';

void main() {
  test('legacy booking notifications are presented with the improved wording', () {
    final notification = AppNotification.fromJson({
      'id': 'notification-1',
      'title': 'Yêu cầu đặt lịch mới',
      'content': 'Hội viên Demo đã gửi yêu cầu đặt lịch lúc 2026-09-30T00:00:00Z.',
      'read': false,
      'createdAt': '2026-09-29T13:00:00Z',
      'referenceId': 'booking-1',
    });

    expect(notification.title, 'Yêu cầu đặt lịch PT mới');
    expect(notification.content, contains('Vui lòng xác nhận hoặc từ chối yêu cầu.'));
    expect(notification.content, isNot(contains('2026-09-30T00:00:00Z')));
  });

  test('trainer booking payload can omit remaining PT sessions', () {
    final booking = PtBooking.fromJson({
      'id': 'booking-1',
      'memberId': 'member-1',
      'memberName': 'Hội viên Demo',
      'memberPhone': '0900000001',
      'memberEmail': 'member.demo@gym.local',
      'trainerId': 'trainer-1',
      'trainerName': 'Huấn luyện viên Demo',
      'availabilityId': 'slot-1',
      'scheduledStartAt': '2026-09-30T00:00:00Z',
      'scheduledEndAt': '2026-09-30T01:00:00Z',
      'status': 'CONFIRMED',
    });

    expect(booking.memberPhone, '0900000001');
    expect(booking.memberEmail, 'member.demo@gym.local');
    expect(booking.remainingPtSessions, isNull);
  });
}
