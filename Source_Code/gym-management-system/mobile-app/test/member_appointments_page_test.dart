import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gym_mobile/features/auth/data/auth_remote_data_source.dart';
import 'package:gym_mobile/features/auth/data/auth_token_storage.dart';
import 'package:gym_mobile/features/gym/data/gym_repository.dart';
import 'package:gym_mobile/features/gym/domain/gym_models.dart';
import 'package:gym_mobile/features/gym/presentation/pages/member_appointments_page.dart';
import 'package:gym_mobile/features/gym/presentation/providers/gym_providers.dart';

void main() {
  testWidgets('member can cancel a booking without a dialog lifecycle error', (
    tester,
  ) async {
    final repository = _FakeGymRepository();
    final startAt = DateTime.now().add(const Duration(days: 2));
    final booking = PtBooking(
      id: 'booking-1',
      memberId: 'member-1',
      memberName: 'Nguyễn Minh',
      memberPhone: '0900000000',
      memberEmail: 'minh@example.com',
      memberAvatarUrl: null,
      trainerId: 'trainer-1',
      trainerName: 'PT An',
      trainerAvatarUrl: null,
      availabilityId: 'slot-1',
      startAt: startAt,
      endAt: startAt.add(const Duration(hours: 1)),
      status: BookingStatus.confirmed,
      rejectionReason: null,
      cancelReason: null,
      ratingStars: null,
      reviewComment: null,
      remainingPtSessions: 3,
    );

    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          gymRepositoryProvider.overrideWithValue(repository),
          memberBookingsProvider.overrideWith((_) async => [booking]),
        ],
        child: const MaterialApp(
          home: Scaffold(body: MemberAppointmentsPage()),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.widgetWithText(OutlinedButton, 'Hủy lịch'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextFormField), 'Có việc đột xuất');
    await tester.tap(find.widgetWithText(FilledButton, 'Xác nhận'));
    await tester.pumpAndSettle();

    expect(repository.cancelledReason, 'Có việc đột xuất');
    expect(find.text('Hủy lịch tập'), findsNothing);
    expect(tester.takeException(), isNull);
  });
}

class _FakeGymRepository extends GymRepository {
  _FakeGymRepository()
    : super(
        AuthRemoteDataSource(AuthTokenStorage(const FlutterSecureStorage())),
      );

  String? cancelledReason;

  @override
  Future<void> cancelMember(String id, String reason) async {
    cancelledReason = reason;
  }
}
