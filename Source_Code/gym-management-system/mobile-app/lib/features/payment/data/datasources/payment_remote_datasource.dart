import '../../../auth/data/auth_remote_data_source.dart';

class PaymentRemoteDataSource {
  final AuthRemoteDataSource api;

  PaymentRemoteDataSource(this.api);

  Future<String> createVNPayUrl(String packageId) async {
    final response = await api.post(
      '/api/v1/payments/vnpay/create-url?packageId=$packageId',
    );
    return response['url'] as String;
  }
}
