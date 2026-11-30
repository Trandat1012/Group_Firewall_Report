class MemberProfileModel {
  final String id;
  final String phone;
  final String email;
  final String fullName;
  final String gender;
  final String? birthDate;
  final String? address;
  final String? avatarUrl;
  final String? memberCode;
  final String? joinDate;
  final double? height;
  final double? weight;
  final double? bmi;
  final String? activePackageName;
  final String? activePackageStatus;
  final String? membershipEndDate;
  final String? activeSubscriptionId;
  final String? activePackageId;

  MemberProfileModel({
    required this.id,
    required this.phone,
    required this.email,
    required this.fullName,
    required this.gender,
    this.birthDate,
    this.address,
    this.avatarUrl,
    this.memberCode,
    this.joinDate,
    this.height,
    this.weight,
    this.bmi,
    this.activePackageName,
    this.activePackageStatus,
    this.membershipEndDate,
    this.activeSubscriptionId,
    this.activePackageId,
  });

  factory MemberProfileModel.fromJson(Map<String, dynamic> json) {
    return MemberProfileModel(
      id: json['id'] ?? '',
      phone: json['phone'] ?? '',
      email: json['email'] ?? '',
      fullName: json['fullName'] ?? 'Chưa cập nhật',
      gender: json['gender'] ?? 'UNKNOWN',
      birthDate: json['birthDate'],
      address: json['address'],
      avatarUrl: json['avatarUrl'],
      memberCode: json['memberCode'],
      joinDate: json['joinDate'] is List 
          ? '${json['joinDate'][2]}/${json['joinDate'][1]}/${json['joinDate'][0]}' 
          : json['joinDate']?.toString(),
      height: (json['height'] as num?)?.toDouble(),
      weight: (json['weight'] as num?)?.toDouble(),
      bmi: (json['bmi'] as num?)?.toDouble(),
      activePackageName: json['activePackageName'],
      activePackageStatus: json['activePackageStatus'],
      membershipEndDate: json['membershipEndDate'] is List 
          ? '${json['membershipEndDate'][2]}/${json['membershipEndDate'][1]}/${json['membershipEndDate'][0]}' 
          : json['membershipEndDate']?.toString(),
      activeSubscriptionId: json['activeSubscriptionId'],
      activePackageId: json['activePackageId'],
    );
  }
}
