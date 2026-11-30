enum UserRole { member, trainer, receptionist, admin }

class AuthUser {
  const AuthUser({
    required this.id,
    required this.fullName,
    required this.phone,
    required this.email,
    required this.role,
  });

  final String id;
  final String fullName;
  final String phone;
  final String email;
  final UserRole role;

  factory AuthUser.fromJson(Map<String, dynamic> json) {
    final role = UserRole.values.byName((json['role'] as String).toLowerCase());
    final receivedName = json['fullName'] as String?;
    final fallbackName = switch (role) {
      UserRole.member => 'Hội viên',
      UserRole.trainer => 'Huấn luyện viên',
      UserRole.receptionist => 'Nhân viên lễ tân',
      UserRole.admin => 'Quản trị viên',
    };
    return AuthUser(
      id: json['id'] as String,
      fullName: receivedName == null || receivedName.trim().isEmpty
          ? fallbackName
          : receivedName.trim(),
      phone: json['phone'] as String,
      email: json['email'] as String,
      role: role,
    );
  }

  Map<String, dynamic> toJson() => {
    'id': id,
    'fullName': fullName,
    'phone': phone,
    'email': email,
    'role': role.name.toUpperCase(),
  };
}
