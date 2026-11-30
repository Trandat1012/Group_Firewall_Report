import 'dart:async';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'profile_provider.dart';

final qrCodeProvider =
    AsyncNotifierProvider.autoDispose<QRCodeNotifier, Map<String, dynamic>>(
      QRCodeNotifier.new,
    );

class QRCodeNotifier extends AsyncNotifier<Map<String, dynamic>> {
  Timer? _timer;

  @override
  Future<Map<String, dynamic>> build() {
    ref.onDispose(() {
      _timer?.cancel();
    });
    return _generate();
  }

  Future<Map<String, dynamic>> _generate() async {
    final repository = ref.read(profileRepositoryProvider);
    final qrData = await repository.generateQRCode();

    // Auto-refresh logic (QR code is valid for 30 seconds)
    // We use a fixed 28-second timer to avoid infinite loops caused by clock skew
    // between the device and the server.
    _timer?.cancel();
    _timer = Timer(const Duration(seconds: 28), () {
      refresh();
    });

    return qrData;
  }

  Future<void> refresh() async {
    state = const AsyncLoading();
    try {
      final qrData = await _generate();
      state = AsyncData(qrData);
    } catch (e, st) {
      state = AsyncError(e, st);
    }
  }
}
