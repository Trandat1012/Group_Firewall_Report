import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../gym/presentation/providers/gym_providers.dart';
import '../../../gym/presentation/widgets/gym_widgets.dart';

class AddMeasurementDialog extends ConsumerStatefulWidget {
  const AddMeasurementDialog({
    required this.memberId,
    required this.memberName,
    super.key,
  });

  final String memberId;
  final String memberName;

  @override
  ConsumerState<AddMeasurementDialog> createState() =>
      _AddMeasurementDialogState();
}

class _AddMeasurementDialogState extends ConsumerState<AddMeasurementDialog> {
  final _formKey = GlobalKey<FormState>();
  bool _isLoading = false;

  final _weightController = TextEditingController();
  final _bodyFatController = TextEditingController();
  final _muscleController = TextEditingController();
  final _waterController = TextEditingController();
  final _proteinController = TextEditingController();
  final _noteController = TextEditingController();

  @override
  void dispose() {
    _weightController.dispose();
    _bodyFatController.dispose();
    _muscleController.dispose();
    _waterController.dispose();
    _proteinController.dispose();
    _noteController.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;

    setState(() => _isLoading = true);

    try {
      final request = {
        'weightKg': double.parse(_weightController.text.replaceAll(',', '.')),
        'bodyFatPercent': double.parse(
          _bodyFatController.text.replaceAll(',', '.'),
        ),
        'muscleMassKg': double.parse(
          _muscleController.text.replaceAll(',', '.'),
        ),
        'bodyWaterPercent': double.parse(
          _waterController.text.replaceAll(',', '.'),
        ),
        'proteinPercent': double.parse(
          _proteinController.text.replaceAll(',', '.'),
        ),
        'note': _noteController.text.trim(),
      };

      await ref
          .read(gymRepositoryProvider)
          .addMemberMeasurement(widget.memberId, request);

      if (mounted) {
        Navigator.of(context).pop(true);
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Đã lưu chỉ số cơ thể thành công'),
            backgroundColor: Colors.green,
          ),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(friendlyError(e)),
            backgroundColor: Colors.red,
          ),
        );
      }
    } finally {
      if (mounted) {
        setState(() => _isLoading = false);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Form(
          key: _formKey,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text(
                  'Đo Body · ${widget.memberName}',
                  style: const TextStyle(
                    fontSize: 18,
                    fontWeight: FontWeight.bold,
                    color: Color(0xFF1E293B),
                  ),
                  textAlign: TextAlign.center,
                ),
                const SizedBox(height: 24),
                _buildField(
                  'Cân nặng (kg)',
                  _weightController,
                  Icons.monitor_weight_outlined,
                ),
                const SizedBox(height: 12),
                _buildField(
                  'Cơ xương (kg)',
                  _muscleController,
                  Icons.fitness_center,
                ),
                const SizedBox(height: 12),
                _buildField(
                  'Mỡ cơ thể (%)',
                  _bodyFatController,
                  Icons.local_fire_department_outlined,
                ),
                const SizedBox(height: 12),
                _buildField(
                  'Lượng nước (%)',
                  _waterController,
                  Icons.water_drop_outlined,
                ),
                const SizedBox(height: 12),
                _buildField(
                  'Protein (%)',
                  _proteinController,
                  Icons.egg_alt_outlined,
                ),
                const SizedBox(height: 12),
                TextFormField(
                  controller: _noteController,
                  decoration: InputDecoration(
                    labelText: 'Ghi chú (Không bắt buộc)',
                    prefixIcon: const Icon(
                      Icons.note_alt_outlined,
                      color: Color(0xFF64748B),
                    ),
                    border: OutlineInputBorder(
                      borderRadius: BorderRadius.circular(12),
                    ),
                  ),
                  maxLines: 2,
                ),
                const SizedBox(height: 24),
                Row(
                  children: [
                    Expanded(
                      child: OutlinedButton(
                        onPressed: _isLoading
                            ? null
                            : () => Navigator.of(context).pop(),
                        style: OutlinedButton.styleFrom(
                          padding: const EdgeInsets.symmetric(vertical: 16),
                          shape: RoundedRectangleBorder(
                            borderRadius: BorderRadius.circular(12),
                          ),
                        ),
                        child: const Text('Hủy'),
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: ElevatedButton(
                        onPressed: _isLoading ? null : _submit,
                        style: ElevatedButton.styleFrom(
                          backgroundColor: const Color(0xFF3B82F6),
                          foregroundColor: Colors.white,
                          padding: const EdgeInsets.symmetric(vertical: 16),
                          shape: RoundedRectangleBorder(
                            borderRadius: BorderRadius.circular(12),
                          ),
                        ),
                        child: _isLoading
                            ? const SizedBox(
                                width: 20,
                                height: 20,
                                child: CircularProgressIndicator(
                                  color: Colors.white,
                                  strokeWidth: 2,
                                ),
                              )
                            : const Text('Lưu'),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildField(
    String label,
    TextEditingController controller,
    IconData icon,
  ) {
    return TextFormField(
      controller: controller,
      keyboardType: const TextInputType.numberWithOptions(decimal: true),
      decoration: InputDecoration(
        labelText: label,
        prefixIcon: Icon(icon, color: const Color(0xFF64748B)),
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
      ),
      validator: (value) {
        if (value == null || value.trim().isEmpty) return 'Bắt buộc nhập';
        final number = double.tryParse(value.replaceAll(',', '.'));
        if (number == null) {
          return 'Phải là số hợp lệ';
        }
        if (number < 0) return 'Giá trị không được âm';
        if ((label.contains('(%)')) && number > 100) {
          return 'Tỷ lệ không được vượt quá 100%';
        }
        if (label == 'Cân nặng (kg)' && number <= 0) {
          return 'Cân nặng phải lớn hơn 0';
        }
        return null;
      },
    );
  }
}
