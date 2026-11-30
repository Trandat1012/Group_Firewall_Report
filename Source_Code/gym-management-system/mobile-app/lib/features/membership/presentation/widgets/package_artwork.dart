import '../../data/models/membership_package_model.dart';

abstract final class PackageArtwork {
  static const standard = 'assets/images/packages/standard-3m.jpg';
  static const premium = 'assets/images/packages/premium-6m.jpg';
  static const vip = 'assets/images/packages/vip-12m.jpg';

  static String forPackage(MembershipPackageModel package) {
    final searchable = '${package.packageCode} ${package.name}'.toLowerCase();
    if (searchable.contains('vip') || package.durationDays > 180) {
      return vip;
    }
    if (searchable.contains('premium') || package.durationDays > 90) {
      return premium;
    }
    return standard;
  }
}
