import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gym_mobile/features/auth/data/auth_remote_data_source.dart';
import 'package:gym_mobile/features/auth/data/auth_token_storage.dart';
import 'package:gym_mobile/features/gym/data/gym_repository.dart';
import 'package:gym_mobile/features/gym/domain/gym_models.dart';
import 'package:gym_mobile/features/gym/presentation/pages/trainer_bookings_page.dart';
import 'package:gym_mobile/features/gym/presentation/providers/gym_providers.dart';

void main() {
  testWidgets('reject dialog closes cleanly and submits the reason', (
    tester,
  ) async {
    final repository = _FakeGymRepository();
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
      startAt: DateTime(2026, 10, 8, 9),
      endAt: DateTime(2026, 10, 8, 10),
      status: BookingStatus.pending,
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
          trainerBookingsProvider.overrideWith((_) async => [booking]),
        ],
        child: const MaterialApp(home: TrainerBookingsPage()),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.widgetWithText(OutlinedButton, 'Từ chối'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextFormField), 'Trùng lịch cá nhân');
    await tester.tap(find.widgetWithText(FilledButton, 'Từ chối'));
    await tester.pumpAndSettle();

    expect(repository.rejectedReason, 'Trùng lịch cá nhân');
    expect(find.text('Từ chối yêu cầu'), findsNothing);
    expect(tester.takeException(), isNull);
  });
}

class _FakeGymRepository extends GymRepository {
  _FakeGymRepository()
    : super(
        AuthRemoteDataSource(AuthTokenStorage(const FlutterSecureStorage())),
      );

  String? rejectedReason;

  @override
  Future<void> reject(String id, String reason) async {
    rejectedReason = reason;
  }
}
