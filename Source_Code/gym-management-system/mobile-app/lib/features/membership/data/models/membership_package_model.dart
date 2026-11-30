class MembershipPackageModel {
  final String id;
  final String packageCode;
  final String name;
  final String description;
  final int durationDays;
  final double price;
  final int ptSessionsIncluded;
  final String status;

  MembershipPackageModel({
    required this.id,
    required this.packageCode,
    required this.name,
    required this.description,
    required this.durationDays,
    required this.price,
    required this.ptSessionsIncluded,
    required this.status,
  });

  factory MembershipPackageModel.fromJson(Map<String, dynamic> json) {
    return MembershipPackageModel(
      id: json['id'] ?? '',
      packageCode: json['packageCode'] ?? '',
      name: json['name'] ?? '',
      description: json['description'] ?? '',
      durationDays: json['durationDays'] ?? 0,
      price: (json['price'] as num?)?.toDouble() ?? 0,
      ptSessionsIncluded: json['ptSessionsIncluded'] ?? 0,
      status: json['status'] ?? 'ACTIVE',
    );
  }

  /// Thời hạn dạng chuỗi đọc được (ví dụ: "1 tháng", "12 tháng")
  String get durationLabel {
    if (durationDays % 365 == 0) {
      final years = durationDays ~/ 365;
      return '$years năm';
    }
    if (durationDays % 30 == 0) {
      final months = durationDays ~/ 30;
      return '$months tháng';
    }
    return '$durationDays ngày';
  }

  /// Giá định dạng VNĐ (ví dụ: "1.500.000đ")
  String get priceFormatted {
    final intPrice = price.toInt();
    final formatted = intPrice.toString().replaceAllMapped(
      RegExp(r'(\d)(?=(\d{3})+(?!\d))'),
      (match) => '${match[1]}.',
    );
    return '$formattedđ';
  }
}
