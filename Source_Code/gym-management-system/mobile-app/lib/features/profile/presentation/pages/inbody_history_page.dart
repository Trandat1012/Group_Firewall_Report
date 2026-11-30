import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';

import '../providers/profile_provider.dart';

class InBodyHistoryPage extends ConsumerStatefulWidget {
  const InBodyHistoryPage({super.key});

  @override
  ConsumerState<InBodyHistoryPage> createState() => _InBodyHistoryPageState();
}

class _InBodyHistoryPageState extends ConsumerState<InBodyHistoryPage> {
  int? selectedDays;

  @override
  Widget build(BuildContext context) {
    final historyAsync = ref.watch(inBodyHistoryProvider);

    return Scaffold(
      backgroundColor: const Color(0xFFF8FAFC),
      appBar: AppBar(
        title: const Text(
          'Lịch sử InBody',
          style: TextStyle(
            color: Color(0xFF1E293B),
            fontWeight: FontWeight.bold,
            fontSize: 18,
          ),
        ),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        iconTheme: const IconThemeData(color: Color(0xFF1E293B)),
      ),
      body: historyAsync.when(
        data: (records) {
          final sortedRecords = List<Map<String, dynamic>>.from(records)
            ..sort((a, b) {
              final first = DateTime.parse(a['measuredAt'] as String);
              final second = DateTime.parse(b['measuredAt'] as String);
              return second.compareTo(first);
            });
          final cutoff = selectedDays == null
              ? null
              : DateTime.now().subtract(Duration(days: selectedDays!));
          final filteredRecords = sortedRecords.where((record) {
            if (cutoff == null) return true;
            final measuredAt = DateTime.parse(record['measuredAt'] as String)
                .toLocal();
            return !measuredAt.isBefore(cutoff);
          }).toList();

          return Column(
            children: [
              _PeriodFilter(
                selectedDays: selectedDays,
                onChanged: (value) => setState(() => selectedDays = value),
              ),
              Expanded(
                child: filteredRecords.isEmpty
                    ? Center(
                        child: Text(
                          records.isEmpty
                              ? 'Chưa có lịch sử đo Body.'
                              : 'Không có kết quả trong khoảng thời gian này.',
                          style: const TextStyle(color: Color(0xFF64748B)),
                        ),
                      )
                    : ListView.builder(
                        padding: const EdgeInsets.fromLTRB(0, 6, 0, 20),
                        itemCount: filteredRecords.length,
                        itemBuilder: (context, index) =>
                            _MeasurementCard(record: filteredRecords[index]),
                      ),
              ),
            ],
          );
        },
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (error, _) => Center(child: Text('Lỗi: $error')),
      ),
    );
  }
}

class _PeriodFilter extends StatelessWidget {
  const _PeriodFilter({required this.selectedDays, required this.onChanged});

  final int? selectedDays;
  final ValueChanged<int?> onChanged;

  @override
  Widget build(BuildContext context) => Container(
    margin: const EdgeInsets.fromLTRB(16, 16, 16, 10),
    padding: const EdgeInsets.all(14),
    decoration: BoxDecoration(
      color: Colors.white,
      borderRadius: BorderRadius.circular(16),
      border: Border.all(color: const Color(0xFFE2E8F0)),
      boxShadow: const [BoxShadow(color: Color(0x09000000), blurRadius: 10)],
    ),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Row(
          children: [
            Icon(Icons.filter_alt_outlined, size: 20, color: Color(0xFF246BFD)),
            SizedBox(width: 8),
            Text(
              'Xem theo thời gian',
              style: TextStyle(
                color: Color(0xFF1E293B),
                fontWeight: FontWeight.w800,
              ),
            ),
          ],
        ),
        const SizedBox(height: 12),
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: [
              _PeriodChip(
                label: 'Tất cả',
                selected: selectedDays == null,
                onTap: () => onChanged(null),
              ),
              const SizedBox(width: 8),
              _PeriodChip(
                label: '30 ngày',
                selected: selectedDays == 30,
                onTap: () => onChanged(30),
              ),
              const SizedBox(width: 8),
              _PeriodChip(
                label: '3 tháng',
                selected: selectedDays == 90,
                onTap: () => onChanged(90),
              ),
              const SizedBox(width: 8),
              _PeriodChip(
                label: '6 tháng',
                selected: selectedDays == 180,
                onTap: () => onChanged(180),
              ),
              const SizedBox(width: 8),
              _PeriodChip(
                label: '1 năm',
                selected: selectedDays == 365,
                onTap: () => onChanged(365),
              ),
            ],
          ),
        ),
      ],
    ),
  );
}

class _PeriodChip extends StatelessWidget {
  const _PeriodChip({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => InkWell(
    onTap: onTap,
    borderRadius: BorderRadius.circular(20),
    child: AnimatedContainer(
      duration: const Duration(milliseconds: 160),
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 9),
      decoration: BoxDecoration(
        color: selected ? const Color(0xFF246BFD) : const Color(0xFFF1F5F9),
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(
        label,
        style: TextStyle(
          color: selected ? Colors.white : const Color(0xFF475569),
          fontSize: 12,
          fontWeight: FontWeight.w700,
        ),
      ),
    ),
  );
}

class _MeasurementCard extends StatelessWidget {
  const _MeasurementCard({required this.record});

  final Map<String, dynamic> record;

  @override
  Widget build(BuildContext context) {
    final measuredAt = DateTime.parse(record['measuredAt'] as String).toLocal();
    final date = DateFormat('dd/MM/yyyy').format(measuredAt);
    final time = DateFormat('HH:mm').format(measuredAt);
    final trainer = record['trainerName']?.toString();
    final note = record['note']?.toString() ?? '';

    return Container(
      margin: const EdgeInsets.symmetric(horizontal: 16, vertical: 7),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: const Color(0xFFE8ECF5)),
        boxShadow: const [BoxShadow(color: Color(0x09000000), blurRadius: 10)],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              const Icon(
                Icons.monitor_heart_outlined,
                size: 20,
                color: Color(0xFF246BFD),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  '$date · $time',
                  style: const TextStyle(
                    fontWeight: FontWeight.w800,
                    color: Color(0xFF1E293B),
                  ),
                ),
              ),
              if (trainer != null && trainer.isNotEmpty)
                Text(
                  'PT $trainer',
                  style: const TextStyle(
                    fontSize: 11,
                    color: Color(0xFF64748B),
                  ),
                ),
            ],
          ),
          const Divider(height: 26),
          Wrap(
            spacing: 10,
            runSpacing: 10,
            children: [
              _Metric(
                label: 'Cân nặng',
                value: '${record['weightKg'] ?? '--'} kg',
              ),
              _Metric(
                label: 'Cơ xương',
                value: '${record['muscleMassKg'] ?? '--'} kg',
              ),
              _Metric(
                label: 'Mỡ cơ thể',
                value: '${record['bodyFatPercent'] ?? '--'}%',
              ),
              _Metric(
                label: 'Lượng nước',
                value: '${record['bodyWaterPercent'] ?? '--'}%',
              ),
              _Metric(
                label: 'Protein',
                value: '${record['proteinPercent'] ?? '--'}%',
              ),
            ],
          ),
          if (note.isNotEmpty) ...[
            const SizedBox(height: 14),
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: const Color(0xFFF1F5F9),
                borderRadius: BorderRadius.circular(10),
              ),
              child: Text(
                note,
                style: const TextStyle(fontSize: 12, color: Color(0xFF475569)),
              ),
            ),
          ],
        ],
      ),
    );
  }
}

class _Metric extends StatelessWidget {
  const _Metric({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) => Container(
    width: (MediaQuery.sizeOf(context).width - 64) / 2,
    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
    decoration: BoxDecoration(
      color: const Color(0xFFF8FAFC),
      borderRadius: BorderRadius.circular(12),
    ),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          value,
          style: const TextStyle(
            color: Color(0xFF1E293B),
            fontSize: 16,
            fontWeight: FontWeight.w800,
          ),
        ),
        const SizedBox(height: 3),
        Text(
          label,
          style: const TextStyle(fontSize: 11, color: Color(0xFF64748B)),
        ),
      ],
    ),
  );
}
