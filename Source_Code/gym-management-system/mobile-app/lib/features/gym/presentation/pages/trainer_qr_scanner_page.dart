import 'package:flutter/material.dart';

import '../../../profile/presentation/widgets/check_in_qr_dialog.dart';

/// Huấn luyện viên và hội viên dùng chung một biểu mẫu mã ra/vào.
class TrainerQrScannerPage extends StatelessWidget {
  const TrainerQrScannerPage({super.key});

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: const Color(0xFFF7F8FC),
    appBar: AppBar(
      title: const Text('Mã QR ra vào'),
      backgroundColor: Colors.white,
      surfaceTintColor: Colors.transparent,
    ),
    body: ListView(
      padding: const EdgeInsets.fromLTRB(20, 24, 20, 110),
      children: [
        const Text(
          'Đưa mã cho lễ tân',
          textAlign: TextAlign.center,
          style: TextStyle(
            fontSize: 23,
            fontWeight: FontWeight.w900,
            color: Color(0xFF202638),
          ),
        ),
        const SizedBox(height: 7),
        const Text(
          'Mã dùng để lễ tân xác thực quyền ra vào phòng tập.',
          textAlign: TextAlign.center,
          style: TextStyle(color: Color(0xFF73798B), height: 1.4),
        ),
        const SizedBox(height: 18),
        Center(
          child: Container(
            constraints: const BoxConstraints(maxWidth: 340),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: const Color(0xFFE5EAF5)),
              boxShadow: const [
                BoxShadow(
                  color: Color(0x141D2A57),
                  blurRadius: 24,
                  offset: Offset(0, 10),
                ),
              ],
            ),
            child: const AccessQrPanel(),
          ),
        ),
      ],
    ),
  );
}
