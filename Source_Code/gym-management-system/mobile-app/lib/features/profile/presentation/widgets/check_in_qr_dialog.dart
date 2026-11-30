import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:qr_flutter/qr_flutter.dart';

import '../../../../core/theme/app_theme.dart';
import '../providers/qr_code_provider.dart';

class CheckInQRDialog extends StatelessWidget {
  const CheckInQRDialog({super.key});

  @override
  Widget build(BuildContext context) => Dialog(
    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(24)),
    backgroundColor: Colors.white,
    child: SingleChildScrollView(
      child: AccessQrPanel(onClose: () => Navigator.pop(context)),
    ),
  );
}

/// Giao diện mã ra/vào dùng chung cho cả hội viên và huấn luyện viên.
/// Mã chỉ được tạo khi màn hình mở hoặc khi người dùng chủ động làm mới.
class AccessQrPanel extends ConsumerStatefulWidget {
  const AccessQrPanel({super.key, this.onClose});

  final VoidCallback? onClose;

  @override
  ConsumerState<AccessQrPanel> createState() => _AccessQrPanelState();
}

class _AccessQrPanelState extends ConsumerState<AccessQrPanel> {
  Timer? _clock;
  int _secondsLeft = 0;

  @override
  void initState() {
    super.initState();
    _clock = Timer.periodic(const Duration(seconds: 1), (_) => _updateClock());
  }

  void _updateClock() {
    final expiresAt = ref.read(qrCodeProvider).value?['expiresAtTime'] as int?;
    if (expiresAt == null || !mounted) return;
    final seconds = ((expiresAt - DateTime.now().millisecondsSinceEpoch) / 1000)
        .ceil()
        .clamp(0, 30)
        .toInt();
    if (seconds != _secondsLeft) setState(() => _secondsLeft = seconds);
  }

  @override
  void dispose() {
    _clock?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(qrCodeProvider);
    WidgetsBinding.instance.addPostFrameCallback((_) => _updateClock());
    return Padding(
      padding: const EdgeInsets.all(24),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          const Text(
            'Mã Check-in / Check-out',
            textAlign: TextAlign.center,
            style: TextStyle(
              fontSize: 20,
              fontWeight: FontWeight.w800,
              color: Color(0xFF202638),
            ),
          ),
          const SizedBox(height: 20),
          Container(
            width: 234,
            height: 234,
            padding: const EdgeInsets.all(16),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(18),
              border: Border.all(color: const Color(0xFFE9EEFF), width: 2),
            ),
            child: state.when(
              loading: () => const Center(child: CircularProgressIndicator()),
              error: (error, _) => Center(
                child: Text(
                  'Không thể tạo mã QR\n${error.toString().replaceAll('Exception: ', '')}',
                  textAlign: TextAlign.center,
                  style: const TextStyle(color: Colors.red, fontSize: 12),
                ),
              ),
              data: (data) {
                final token = data['qrToken'] as String?;
                if (token == null || token.isEmpty) {
                  return const Center(child: Text('Không thể tạo mã QR'));
                }
                return Opacity(
                  opacity: _secondsLeft == 0 ? .3 : 1,
                  child: QrImageView(
                    data: token,
                    size: 200,
                    eyeStyle: const QrEyeStyle(
                      eyeShape: QrEyeShape.square,
                      color: AppTheme.primary,
                    ),
                    dataModuleStyle: const QrDataModuleStyle(
                      dataModuleShape: QrDataModuleShape.square,
                      color: Color(0xFF202638),
                    ),
                  ),
                );
              },
            ),
          ),
          const SizedBox(height: 14),
          Text(
            _secondsLeft > 0
                ? 'Mã còn hiệu lực $_secondsLeft giây'
                : 'Mã đã hết hạn',
            style: TextStyle(
              color: _secondsLeft > 0 ? AppTheme.primary : Colors.red,
              fontWeight: FontWeight.w700,
            ),
          ),
          const SizedBox(height: 18),
          Row(
            children: [
              Expanded(
                child: OutlinedButton.icon(
                  onPressed: state.isLoading
                      ? null
                      : () => ref.read(qrCodeProvider.notifier).refresh(),
                  icon: const Icon(Icons.refresh),
                  label: const Text('Làm mới'),
                ),
              ),
              if (widget.onClose != null) ...[
                const SizedBox(width: 10),
                Expanded(
                  child: FilledButton(
                    onPressed: widget.onClose,
                    child: const Text('Đóng'),
                  ),
                ),
              ],
            ],
          ),
        ],
      ),
    );
  }
}
