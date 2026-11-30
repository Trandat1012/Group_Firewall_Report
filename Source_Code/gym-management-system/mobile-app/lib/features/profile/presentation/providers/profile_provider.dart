import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../../auth/presentation/providers/auth_provider.dart';
import '../../data/datasources/profile_remote_datasource.dart';
import '../../data/repositories/profile_repository.dart';
import '../../data/models/member_profile_model.dart';

final profileRemoteDataSourceProvider = Provider<ProfileRemoteDataSource>((ref) {
  return ProfileRemoteDataSource(ref.watch(authRemoteDataSourceProvider));
});

final profileRepositoryProvider = Provider<ProfileRepository>((ref) {
  return ProfileRepository(ref.watch(profileRemoteDataSourceProvider));
});

final profileProvider = FutureProvider<MemberProfileModel>((ref) {
  ref.watch(authProvider).value?.session?.user.id;
  final repository = ref.watch(profileRepositoryProvider);
  return repository.getMyProfile();
});

final inBodyHistoryProvider = FutureProvider.autoDispose<List<Map<String, dynamic>>>((ref) {
  final repository = ref.watch(profileRepositoryProvider);
  return repository.getInBodyHistory();
});
