import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../gym/presentation/widgets/gym_widgets.dart';
import '../../data/models/membership_package_model.dart';
import '../providers/membership_provider.dart';
import '../../../profile/presentation/providers/profile_provider.dart';
import 'membership_package_detail_page.dart';
import '../widgets/package_artwork.dart';

enum PackageFilter { all, purchased, notPurchased }
enum PackageSort { none, priceAsc, priceDesc }

class PackageFilterNotifier extends Notifier<PackageFilter> {
  @override
  PackageFilter build() => PackageFilter.all;
  void update(PackageFilter value) => state = value;
}

class PackageSortNotifier extends Notifier<PackageSort> {
  @override
  PackageSort build() => PackageSort.none;
  void update(PackageSort value) => state = value;
}

final packageFilterProvider = NotifierProvider<PackageFilterNotifier, PackageFilter>(PackageFilterNotifier.new);
final packageSortProvider = NotifierProvider<PackageSortNotifier, PackageSort>(PackageSortNotifier.new);

class MembershipPackagesPage extends ConsumerWidget {
  const MembershipPackagesPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final packagesAsync = ref.watch(membershipPackagesProvider);
    final filter = ref.watch(packageFilterProvider);
    final sort = ref.watch(packageSortProvider);
    final profile = ref.watch(profileProvider).value;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Gói tập Gym'),
        backgroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
        actions: [
          IconButton(
            icon: const Icon(Icons.filter_list),
            onPressed: () => _showFilterBottomSheet(context, ref),
          ),
        ],
      ),
      body: Column(
        children: [
          if (filter != PackageFilter.all || sort != PackageSort.none)
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
              color: const Color(0xFFF0F4FF),
              child: Row(
                children: [
                  const Icon(Icons.filter_alt_outlined, size: 18, color: AppTheme.primary),
                  const SizedBox(width: 8),
                  Expanded(
                    child: Text(
                      'Đang hiển thị: ${filter == PackageFilter.purchased ? 'Đã mua' : filter == PackageFilter.notPurchased ? 'Chưa mua' : 'Tất cả'}${sort == PackageSort.priceAsc ? ', Giá tăng dần' : sort == PackageSort.priceDesc ? ', Giá giảm dần' : ''}',
                      style: const TextStyle(
                        fontSize: 13,
                        color: AppTheme.primary,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                  ),
                  InkWell(
                    onTap: () {
                      ref.read(packageFilterProvider.notifier).update(PackageFilter.all);
                      ref.read(packageSortProvider.notifier).update(PackageSort.none);
                    },
                    child: const Text(
                      'Xóa',
                      style: TextStyle(
                        fontSize: 14,
                        color: Color(0xFFD32F2F),
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                ],
              ),
            ),
          Expanded(
            child: packagesAsync.when(
              loading: () => const LoadingOrError(),
        error: (err, _) => LoadingOrError(
          error: err,
          onRetry: () => ref.invalidate(membershipPackagesProvider),
        ),
        data: (data) {
          var filtered = data.where((p) {
            if (filter == PackageFilter.purchased) {
              return profile?.activePackageId == p.id;
            }
            if (filter == PackageFilter.notPurchased) {
              return profile?.activePackageId != p.id;
            }
            return true;
          }).toList();

          if (sort == PackageSort.priceAsc) {
            filtered.sort((a, b) => a.price.compareTo(b.price));
          } else if (sort == PackageSort.priceDesc) {
            filtered.sort((a, b) => b.price.compareTo(a.price));
          }

          if (filtered.isEmpty) {
            return const EmptyState(
              icon: Icons.card_membership,
              message: 'Không tìm thấy gói tập phù hợp.',
            );
          }
          return ListView.separated(
            padding: const EdgeInsets.all(16),
            itemCount: filtered.length,
            separatorBuilder: (_, _) => const SizedBox(height: 16),
            itemBuilder: (context, index) {
              final pkg = filtered[index];
              return _PackageCard(pkg: pkg);
            },
          );
        },
      ),
      )],
      ),
    );
  }

  void _showFilterBottomSheet(BuildContext context, WidgetRef ref) {
    showModalBottomSheet(
      context: context,
      backgroundColor: Colors.white,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
      ),
      builder: (context) {
        return Consumer(
          builder: (context, ref, child) {
            return Padding(
              padding: const EdgeInsets.all(24.0),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                'Lọc & Sắp xếp',
                style: TextStyle(
                  fontSize: 20,
                  fontWeight: FontWeight.w800,
                  color: Color(0xFF202638),
                ),
              ),
              const SizedBox(height: 24),
              const Text(
                'Trạng thái',
                style: TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.w700,
                  color: Color(0xFF202638),
                ),
              ),
              const SizedBox(height: 12),
              Wrap(
                spacing: 12,
                children: [
                  _FilterChip(
                    label: 'Tất cả',
                    selected: ref.watch(packageFilterProvider) == PackageFilter.all,
                    onSelected: () => ref.read(packageFilterProvider.notifier).update(PackageFilter.all),
                  ),
                  _FilterChip(
                    label: 'Đã mua',
                    selected: ref.watch(packageFilterProvider) == PackageFilter.purchased,
                    onSelected: () => ref.read(packageFilterProvider.notifier).update(PackageFilter.purchased),
                  ),
                  _FilterChip(
                    label: 'Chưa mua',
                    selected: ref.watch(packageFilterProvider) == PackageFilter.notPurchased,
                    onSelected: () => ref.read(packageFilterProvider.notifier).update(PackageFilter.notPurchased),
                  ),
                ],
              ),
              const SizedBox(height: 24),
              const Text(
                'Sắp xếp theo giá',
                style: TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.w700,
                  color: Color(0xFF202638),
                ),
              ),
              const SizedBox(height: 12),
              Wrap(
                spacing: 12,
                children: [
                  _FilterChip(
                    label: 'Mặc định',
                    selected: ref.watch(packageSortProvider) == PackageSort.none,
                    onSelected: () => ref.read(packageSortProvider.notifier).update(PackageSort.none),
                  ),
                  _FilterChip(
                    label: 'Giá tăng dần',
                    selected: ref.watch(packageSortProvider) == PackageSort.priceAsc,
                    onSelected: () => ref.read(packageSortProvider.notifier).update(PackageSort.priceAsc),
                  ),
                  _FilterChip(
                    label: 'Giá giảm dần',
                    selected: ref.watch(packageSortProvider) == PackageSort.priceDesc,
                    onSelected: () => ref.read(packageSortProvider.notifier).update(PackageSort.priceDesc),
                  ),
                ],
              ),
              const SizedBox(height: 32),
              SizedBox(
                width: double.infinity,
                child: FilledButton(
                  onPressed: () => Navigator.pop(context),
                  style: FilledButton.styleFrom(
                    padding: const EdgeInsets.symmetric(vertical: 16),
                    backgroundColor: AppTheme.primary,
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12),
                    ),
                  ),
                  child: const Text(
                    'Xong',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 16),
                  ),
                ),
              ),
            ],
          ),
        );
          },
        );
      },
    );
  }
}

class _FilterChip extends StatelessWidget {
  const _FilterChip({
    required this.label,
    required this.selected,
    required this.onSelected,
  });

  final String label;
  final bool selected;
  final VoidCallback onSelected;

  @override
  Widget build(BuildContext context) {
    return ChoiceChip(
      label: Text(label),
      selected: selected,
      onSelected: (_) => onSelected(),
      selectedColor: AppTheme.primary,
      backgroundColor: const Color(0xFFF0F4FF),
      labelStyle: TextStyle(
        color: selected ? Colors.white : const Color(0xFF4D5365),
        fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
      ),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(20),
        side: BorderSide(
          color: selected ? AppTheme.primary : const Color(0xFFE3E9FF),
        ),
      ),
      showCheckmark: false,
    );
  }
}

class _PackageCard extends StatelessWidget {
  const _PackageCard({required this.pkg});

  final MembershipPackageModel pkg;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: () => Navigator.push(
        context,
        MaterialPageRoute(builder: (_) => MembershipPackageDetailPage(pkg: pkg)),
      ),
      borderRadius: BorderRadius.circular(16),
      child: Container(
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: const Color(0xFFE3E9FF), width: 1.5),
        boxShadow: const [
          BoxShadow(
            color: Color(0x0A000000),
            blurRadius: 10,
            offset: Offset(0, 4),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          ClipRRect(
            borderRadius: const BorderRadius.vertical(top: Radius.circular(14)),
            child: AspectRatio(
              aspectRatio: 16 / 7,
              child: Image.asset(
                PackageArtwork.forPackage(pkg),
                fit: BoxFit.cover,
              ),
            ),
          ),
          Container(
            padding: const EdgeInsets.all(16),
            decoration: const BoxDecoration(
              color: Color(0xFFF0F4FF),
            ),
            child: Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        pkg.name,
                        style: const TextStyle(
                          fontSize: 18,
                          fontWeight: FontWeight.w800,
                          color: Color(0xFF202638),
                        ),
                      ),
                      const SizedBox(height: 4),
                      Text(
                        pkg.packageCode,
                        style: const TextStyle(
                          fontSize: 12,
                          color: AppTheme.primary,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ],
                  ),
                ),
                Text(
                  pkg.priceFormatted,
                  style: const TextStyle(
                    fontSize: 20,
                    fontWeight: FontWeight.w800,
                    color: AppTheme.primary,
                  ),
                ),
              ],
            ),
          ),
          Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (pkg.description.isNotEmpty) ...[
                  Text(
                    pkg.description,
                    style: const TextStyle(
                      fontSize: 13,
                      color: Color(0xFF4D5365),
                      height: 1.4,
                    ),
                  ),
                  const SizedBox(height: 16),
                  const Divider(color: Color(0xFFE3E9FF), height: 1),
                  const SizedBox(height: 16),
                ],
                _BenefitRow(
                  icon: Icons.calendar_today_outlined,
                  text: 'Thời hạn: ${pkg.durationLabel}',
                ),
                const SizedBox(height: 12),
                _BenefitRow(
                  icon: Icons.sports_gymnastics_outlined,
                  text: pkg.ptSessionsIncluded > 0
                      ? 'Tặng ${pkg.ptSessionsIncluded} buổi tập với PT'
                      : 'Không bao gồm buổi tập với PT',
                  active: pkg.ptSessionsIncluded > 0,
                ),
                const SizedBox(height: 20),
                SizedBox(
                  width: double.infinity,
                  child: FilledButton(
                    onPressed: () => Navigator.push(
                      context,
                      MaterialPageRoute(builder: (_) => MembershipPackageDetailPage(pkg: pkg)),
                    ),
                    style: FilledButton.styleFrom(
                      padding: const EdgeInsets.symmetric(vertical: 14),
                      backgroundColor: const Color(0xFFF0F4FF),
                      foregroundColor: AppTheme.primary,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(10),
                      ),
                    ),
                    child: const Text(
                      'Xem chi tiết',
                      style: TextStyle(fontWeight: FontWeight.w700),
                    ),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    ),
    );
  }
}

class _BenefitRow extends StatelessWidget {
  const _BenefitRow({
    required this.icon,
    required this.text,
    this.active = true,
  });

  final IconData icon;
  final String text;
  final bool active;

  @override
  Widget build(BuildContext context) {
    final color = active ? const Color(0xFF202638) : const Color(0xFF9DA5B8);
    return Row(
      children: [
        Icon(icon, size: 20, color: active ? AppTheme.primary : color),
        const SizedBox(width: 12),
        Expanded(
          child: Text(
            text,
            style: TextStyle(fontSize: 14, color: color, fontWeight: active ? FontWeight.w600 : FontWeight.w400),
          ),
        ),
      ],
    );
  }
}
