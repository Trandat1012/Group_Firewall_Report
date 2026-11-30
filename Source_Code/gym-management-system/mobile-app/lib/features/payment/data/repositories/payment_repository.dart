import '../datasources/payment_remote_datasource.dart';

class PaymentRepository {
  final PaymentRemoteDataSource remoteDataSource;

  PaymentRepository(this.remoteDataSource);

  Future<String> createVNPayUrl(String packageId) async {
    return remoteDataSource.createVNPayUrl(packageId);
  }
}
