import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../auth/presentation/providers/auth_provider.dart';
import '../../../gym/presentation/widgets/gym_widgets.dart';
import '../../../profile/presentation/providers/profile_provider.dart';

import 'package:intl/intl.dart';

class MembershipHoldRequestPage extends ConsumerStatefulWidget {
  const MembershipHoldRequestPage({super.key});

  @override
  ConsumerState<MembershipHoldRequestPage> createState() =>
      _MembershipHoldRequestPageState();
}

class _MembershipHoldRequestPageState
    extends ConsumerState<MembershipHoldRequestPage> {
  final _formKey = GlobalKey<FormState>();
  final _reasonController = TextEditingController();

  DateTime? _startDate;
  DateTime? _endDate;
  bool _isSubmitting = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) ref.invalidate(profileProvider);
    });
  }

  DateTime _addMonths(DateTime date, int months) {
    final targetMonth = date.month + months;
    final firstOfFollowingMonth = DateTime(date.year, targetMonth + 1, 1);
    final lastDay = firstOfFollowingMonth.subtract(const Duration(days: 1)).day;
    return DateTime(date.year, targetMonth, date.day.clamp(1, lastDay).toInt());
  }

  @override
  void dispose() {
    _reasonController.dispose();
    super.dispose();
  }

  Future<void> _pickDate({required bool isStart}) async {
    final now = DateTime.now();
    if (!isStart && _startDate == null) {
      showMessage(context, 'Vui lòng chọn ngày bắt đầu trước', error: true);
      return;
    }
    final minimumEndDate = _startDate == null
        ? now
        : _addMonths(_startDate!, 6);
    final maximumEndDate = _startDate == null
        ? now
        : _addMonths(_startDate!, 12);
    final initialDate = isStart
        ? (_startDate ?? now)
        : (_endDate ?? minimumEndDate);
    final firstDate = isStart ? now : minimumEndDate;

    final picked = await showDatePicker(
      context: context,
      initialDate: initialDate,
      firstDate: firstDate,
      lastDate: isStart ? now.add(const Duration(days: 365)) : maximumEndDate,
    );

    if (picked != null) {
      setState(() {
        if (isStart) {
          _startDate = picked;
          if (_endDate != null &&
              (_endDate!.isBefore(_addMonths(_startDate!, 6)) ||
                  _endDate!.isAfter(_addMonths(_startDate!, 12)))) {
            _endDate = null;
          }
        } else {
          _endDate = picked;
        }
      });
    }
  }

  Future<void> _submitRequest() async {
    if (_startDate == null || _endDate == null) {
      showMessage(
        context,
        'Vui lòng chọn đầy đủ thời gian bắt đầu và kết thúc',
        error: true,
      );
      return;
    }

    if (_endDate!.isBefore(_addMonths(_startDate!, 6))) {
      showMessage(
        context,
        'Thời gian bảo lưu tối thiểu là 6 tháng',
        error: true,
      );
      return;
    }

    if (_endDate!.isAfter(_addMonths(_startDate!, 12))) {
      showMessage(context, 'Thời gian bảo lưu tối đa là 1 năm', error: true);
      return;
    }

    if (!_formKey.currentState!.validate()) return;

    setState(() => _isSubmitting = true);
    FocusScope.of(context).unfocus();

    try {
      final api = ref.read(authRemoteDataSourceProvider);
      final dateFormat = DateFormat('yyyy-MM-dd');
      await api.post(
        '/api/v1/hold-requests',
        data: {
          'startDate': dateFormat.format(_startDate!),
          'endDate': dateFormat.format(_endDate!),
          'reason': _reasonController.text.trim(),
        },
      );

      if (!mounted) return;
      showMessage(
        context,
        'Gửi yêu cầu bảo lưu thành công, vui lòng chờ hệ thống xét duyệt',
      );
      Navigator.pop(context);
    } on DioException catch (e) {
      if (!mounted) return;
      final msg = (e.response?.data is Map)
          ? (e.response!.data as Map)['message'] as String? ?? 'Có lỗi xảy ra'
          : 'Có lỗi xảy ra';
      showMessage(context, msg, error: true);
    } catch (_) {
      if (!mounted) return;
      showMessage(context, 'Có lỗi xảy ra, vui lòng thử lại', error: true);
    } finally {
      if (mounted) setState(() => _isSubmitting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final dateFormat = DateFormat('dd/MM/yyyy');
    final profile = ref.watch(profileProvider);
    final isOnHold = profile.value?.activePackageStatus == 'ON_HOLD';

    return Scaffold(
      appBar: AppBar(
        title: const Text('Yêu cầu bảo lưu'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
      ),
      body: profile.isLoading
          ? const Center(child: CircularProgressIndicator())
          : profile.hasError
          ? const Center(child: Text('Không thể tải trạng thái gói tập'))
          : isOnHold
          ? const _ActiveHoldNotice()
          : SingleChildScrollView(
              padding: const EdgeInsets.all(16),
              child: Form(
                key: _formKey,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Container(
                      padding: const EdgeInsets.all(16),
                      decoration: BoxDecoration(
                        color: const Color(0xFFFFF9E6),
                        borderRadius: BorderRadius.circular(12),
                        border: Border.all(color: const Color(0xFFFFD54F)),
                      ),
                      child: const Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Icon(Icons.info_outline, color: Color(0xFFF57F17)),
                          SizedBox(width: 12),
                          Expanded(
                            child: Text(
                              'Lưu ý: Thời gian bảo lưu tối đa là 90 ngày (3 tháng). Bạn chỉ có thể bảo lưu khi gói tập đang còn hạn sử dụng.',
                              style: TextStyle(
                                fontSize: 13,
                                color: Color(0xFF825A00),
                                height: 1.4,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 24),

                    Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              const Text(
                                'Từ ngày',
                                style: TextStyle(
                                  fontSize: 14,
                                  fontWeight: FontWeight.w600,
                                  color: Color(0xFF4D5365),
                                ),
                              ),
                              const SizedBox(height: 8),
                              InkWell(
                                onTap: () => _pickDate(isStart: true),
                                borderRadius: BorderRadius.circular(10),
                                child: Container(
                                  padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
                                  decoration: BoxDecoration(
                                    color: const Color(0xFFF4F5F7),
                                    borderRadius: BorderRadius.circular(10),
                                    border: Border.all(color: const Color(0xFFE3E9FF)),
                                  ),
                                  child: Row(
                                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                    children: [
                                      Text(
                                        _startDate != null ? dateFormat.format(_startDate!) : 'Chọn ngày',
                                        style: TextStyle(
                                          fontSize: 15,
                                          color: _startDate != null ? const Color(0xFF202638) : const Color(0xFF9DA5B8),
                                        ),
                                      ),
                                      const Icon(Icons.calendar_today, size: 18, color: AppTheme.primary),
                                    ],
                                  ),
                                ),
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(width: 16),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              const Text(
                                'Đến ngày',
                                style: TextStyle(
                                  fontSize: 14,
                                  fontWeight: FontWeight.w600,
                                  color: Color(0xFF4D5365),
                                ),
                              ),
                              const SizedBox(height: 8),
                              InkWell(
                                onTap: () => _pickDate(isStart: false),
                                borderRadius: BorderRadius.circular(10),
                                child: Container(
                                  padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
                                  decoration: BoxDecoration(
                                    color: const Color(0xFFF4F5F7),
                                    borderRadius: BorderRadius.circular(10),
                                    border: Border.all(color: const Color(0xFFE3E9FF)),
                                  ),
                                  child: Row(
                                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                    children: [
                                      Text(
                                        _endDate != null ? dateFormat.format(_endDate!) : 'Chọn ngày',
                                        style: TextStyle(
                                          fontSize: 15,
                                          color: _endDate != null ? const Color(0xFF202638) : const Color(0xFF9DA5B8),
                                        ),
                                      ),
                                      const Icon(Icons.calendar_today, size: 18, color: AppTheme.primary),
                                    ],
                                  ),
                                ),
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 20),

                    const Text(
                      'Lý do bảo lưu',
                      style: TextStyle(
                        fontSize: 14,
                        fontWeight: FontWeight.w600,
                        color: Color(0xFF4D5365),
                      ),
                    ),
                    const SizedBox(height: 8),
                    TextFormField(
                      controller: _reasonController,
                      maxLines: 4,
                      keyboardType: TextInputType.multiline,
                      textCapitalization: TextCapitalization.sentences,
                      decoration: InputDecoration(
                        hintText: 'Nhập lý do chi tiết (VD: Đi công tác dài ngày, vấn đề sức khỏe...)',
                        hintStyle: const TextStyle(color: Color(0xFF9DA5B8), fontSize: 14),
                        filled: true,
                        fillColor: const Color(0xFFF4F5F7),
                        border: OutlineInputBorder(
                          borderRadius: BorderRadius.circular(10),
                          borderSide: const BorderSide(color: Color(0xFFE3E9FF)),
                        ),
                        enabledBorder: OutlineInputBorder(
                          borderRadius: BorderRadius.circular(10),
                          borderSide: const BorderSide(color: Color(0xFFE3E9FF)),
                        ),
                        focusedBorder: OutlineInputBorder(
                          borderRadius: BorderRadius.circular(10),
                          borderSide: const BorderSide(color: AppTheme.primary, width: 1.5),
                        ),
                      ),
                      validator: (value) {
                        if (value == null || value.trim().isEmpty) {
                          return 'Vui lòng nhập lý do bảo lưu';
                        }
                        return null;
                      },
                    ),
                    const SizedBox(height: 32),
                    Row(
                      children: [
                        Expanded(
                          child: OutlinedButton(
                            onPressed: _isSubmitting ? null : () {
                              // Đóng biểu mẫu không lưu (Alternate Flow 3.a)
                              Navigator.pop(context);
                            },
                            style: OutlinedButton.styleFrom(
                              padding: const EdgeInsets.symmetric(vertical: 16),
                              side: const BorderSide(color: Color(0xFFD74848)),
                              foregroundColor: const Color(0xFFD74848),
                              shape: RoundedRectangleBorder(
                                borderRadius: BorderRadius.circular(12),
                              ),
                            ),
                            child: const Text(
                              'HỦY BỎ',
                              style: TextStyle(fontSize: 15, fontWeight: FontWeight.w700),
                            ),
                          ),
                        ),
                        const SizedBox(width: 16),
                        Expanded(
                          flex: 2,
                          child: FilledButton(
                            onPressed: _isSubmitting ? null : _submitRequest,
                            style: FilledButton.styleFrom(
                              padding: const EdgeInsets.symmetric(vertical: 16),
                              shape: RoundedRectangleBorder(
                                borderRadius: BorderRadius.circular(12),
                              ),
                            ),
                            child: _isSubmitting
                                ? const SizedBox(
                                    height: 20,
                                    width: 20,
                                    child: CircularProgressIndicator(
                                      strokeWidth: 2,
                                      color: Colors.white,
                                    ),
                                  )
                                : const Text(
                                    'GỬI YÊU CẦU',
                                    style: TextStyle(fontSize: 15, fontWeight: FontWeight.w700),
                                  ),
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ),
    );
  }
}

class _ActiveHoldNotice extends StatelessWidget {
  const _ActiveHoldNotice();

  @override
  Widget build(BuildContext context) {
    return Center(
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(24),
        child: Container(
          constraints: const BoxConstraints(maxWidth: 420),
          padding: const EdgeInsets.all(24),
          decoration: BoxDecoration(
            color: const Color(0xFFFFF8E1),
            borderRadius: BorderRadius.circular(18),
            border: Border.all(color: const Color(0xFFFFCC66)),
          ),
          child: const Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(
                Icons.pause_circle_filled_rounded,
                size: 52,
                color: Color(0xFFF5A623),
              ),
              SizedBox(height: 14),
              Text(
                'Gói tập đang bảo lưu',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 20, fontWeight: FontWeight.w800),
              ),
              SizedBox(height: 8),
              Text(
                'Yêu cầu bảo lưu của bạn đã được duyệt. Bạn không cần gửi thêm yêu cầu mới.',
                textAlign: TextAlign.center,
                style: TextStyle(color: Color(0xFF6F5A24), height: 1.4),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
