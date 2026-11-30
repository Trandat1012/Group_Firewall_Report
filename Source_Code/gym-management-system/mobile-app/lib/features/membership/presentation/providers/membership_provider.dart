import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../auth/presentation/providers/auth_provider.dart';
import '../../data/datasources/membership_remote_datasource.dart';
import '../../data/models/membership_package_model.dart';

final membershipRemoteDataSourceProvider = Provider<MembershipRemoteDataSource>(
  (ref) {
    return MembershipRemoteDataSource(ref.watch(authRemoteDataSourceProvider));
  },
);

final membershipPackagesProvider = FutureProvider<List<MembershipPackageModel>>(
  (ref) {
    ref.watch(authProvider);
    final dataSource = ref.watch(membershipRemoteDataSourceProvider);
    return dataSource.getPackages();
  },
);

final guestMembershipPackagesProvider =
    FutureProvider<List<MembershipPackageModel>>((ref) {
      final dataSource = ref.watch(membershipRemoteDataSourceProvider);
      return dataSource.getPublicPackages();
    });
