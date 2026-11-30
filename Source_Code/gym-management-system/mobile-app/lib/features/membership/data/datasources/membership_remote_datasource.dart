import '../../../auth/data/auth_remote_data_source.dart';
import '../models/membership_package_model.dart';

class MembershipRemoteDataSource {
  MembershipRemoteDataSource(this._api);

  final AuthRemoteDataSource _api;

  Future<List<MembershipPackageModel>> getPackages() async {
    final data = await _api.get('/api/v1/packages');
    return _parsePackages(data);
  }

  Future<List<MembershipPackageModel>> getPublicPackages() async {
    final data = await _api.getPublic('/api/v1/packages/public');
    return _parsePackages(data);
  }

  List<MembershipPackageModel> _parsePackages(dynamic data) {
    return (data as List)
        .map(
          (json) => MembershipPackageModel.fromJson(
            Map<String, dynamic>.from(json as Map),
          ),
        )
        .toList();
  }
}
