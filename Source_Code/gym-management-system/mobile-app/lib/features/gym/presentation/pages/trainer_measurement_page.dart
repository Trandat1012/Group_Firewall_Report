import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../profile/presentation/widgets/add_measurement_dialog.dart';
import '../../domain/gym_models.dart';
import '../providers/gym_providers.dart';
import '../widgets/gym_widgets.dart';

class TrainerMeasurementPage extends ConsumerWidget {
  const TrainerMeasurementPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final bookings = ref.watch(trainerBookingsProvider);

    return Scaffold(
      backgroundColor: const Color(0xFFF7F8FC),
      appBar: AppBar(
        title: const Text('Đo Body hội viên'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
      ),
      body: bookings.when(
        loading: () => const LoadingOrError(),
        error: (error, _) => LoadingOrError(error: error),
        data: (items) {
          final members = <String, PtBooking>{};
          for (final booking in items) {
            members.putIfAbsent(booking.memberId, () => booking);
          }
          final memberList = members.values.toList()
            ..sort((a, b) => a.memberName.compareTo(b.memberName));

          if (memberList.isEmpty) {
            return const EmptyState(
              icon: Icons.monitor_heart_outlined,
              message: 'Chưa có hội viên nào đã đặt lịch với bạn',
            );
          }

          return ListView(
            padding: const EdgeInsets.fromLTRB(16, 16, 16, 28),
            children: [
              ...memberList.map(
                (member) => Container(
                  margin: const EdgeInsets.only(bottom: 10),
                  decoration: BoxDecoration(
                    color: Colors.white,
                    borderRadius: BorderRadius.circular(16),
                    border: Border.all(color: const Color(0xFFE8ECF5)),
                  ),
                  child: ListTile(
                    contentPadding: const EdgeInsets.symmetric(
                      horizontal: 14,
                      vertical: 7,
                    ),
                    leading: AvatarImage(
                      name: member.memberName,
                      url: member.memberAvatarUrl,
                      radius: 23,
                    ),
                    title: Text(
                      member.memberName,
                      style: const TextStyle(fontWeight: FontWeight.w800),
                    ),
                    subtitle: Text(
                      member.memberPhone.isEmpty
                          ? 'Hội viên của bạn'
                          : member.memberPhone,
                    ),
                    trailing: const Icon(
                      Icons.chevron_right_rounded,
                      color: AppTheme.primary,
                    ),
                    onTap: () => showDialog<bool>(
                      context: context,
                      builder: (_) => AddMeasurementDialog(
                        memberId: member.memberId,
                        memberName: member.memberName,
                      ),
                    ),
                  ),
                ),
              ),
            ],
          );
        },
      ),
    );
  }
}
