import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../../auth/presentation/providers/auth_provider.dart';
import '../../data/datasources/payment_remote_datasource.dart';
import '../../data/repositories/payment_repository.dart';

final paymentRemoteDataSourceProvider = Provider<PaymentRemoteDataSource>((ref) {
  final api = ref.watch(authRemoteDataSourceProvider);
  return PaymentRemoteDataSource(api);
});

final paymentRepositoryProvider = Provider<PaymentRepository>((ref) {
  return PaymentRepository(ref.watch(paymentRemoteDataSourceProvider));
});

class PaymentState {
  final bool isLoading;
  final String? error;

  PaymentState({this.isLoading = false, this.error});
}

final paymentProvider = AsyncNotifierProvider<PaymentNotifier, PaymentState>(
  PaymentNotifier.new,
);

class PaymentNotifier extends AsyncNotifier<PaymentState> {
  @override
  PaymentState build() {
    return PaymentState();
  }

  Future<String?> createVNPayUrl(String packageId) async {
    state = AsyncData(PaymentState(isLoading: true));
    try {
      final repository = ref.read(paymentRepositoryProvider);
      final url = await repository.createVNPayUrl(packageId);
      state = AsyncData(PaymentState(isLoading: false));
      return url;
    } catch (e) {
      state = AsyncData(PaymentState(isLoading: false, error: e.toString()));
      return null;
    }
  }
}
