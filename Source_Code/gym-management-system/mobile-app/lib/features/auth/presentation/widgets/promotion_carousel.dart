import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_theme.dart';
import '../../../membership/data/models/membership_package_model.dart';
import '../../../membership/presentation/pages/membership_package_detail_page.dart';
import '../../../membership/presentation/providers/membership_provider.dart';
import '../../../membership/presentation/widgets/package_artwork.dart';

class PromotionCarousel extends ConsumerStatefulWidget {
  const PromotionCarousel({super.key});

  @override
  ConsumerState<PromotionCarousel> createState() => _PromotionCarouselState();
}

class _PromotionCarouselState extends ConsumerState<PromotionCarousel> {
  late final PageController _pageController;
  int _currentPage = 0;

  @override
  void initState() {
    super.initState();
    _pageController = PageController(initialPage: 3000);
  }

  @override
  void dispose() {
    _pageController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final packages = ref.watch(guestMembershipPackagesProvider);

    return Container(
      height: 238,
      clipBehavior: Clip.antiAlias,
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(16),
        boxShadow: const [
          BoxShadow(
            color: Color(0x1A000000),
            blurRadius: 10,
            offset: Offset(0, 4),
          ),
        ],
      ),
      child: packages.when(
        loading: () => const _CarouselMessage(
          child: CircularProgressIndicator(strokeWidth: 2),
        ),
        error: (_, _) => _CarouselMessage(
          child: TextButton.icon(
            onPressed: () => ref.invalidate(guestMembershipPackagesProvider),
            icon: const Icon(Icons.refresh),
            label: const Text('Tải lại các gói tập'),
          ),
        ),
        data: (items) {
          if (items.isEmpty) {
            return const _CarouselMessage(
              child: Text('Hiện chưa có gói tập đang mở bán.'),
            );
          }

          final activePage = _currentPage % items.length;
          return Column(
            children: [
              Expanded(
                child: PageView.builder(
                  controller: _pageController,
                  onPageChanged: (page) =>
                      setState(() => _currentPage = page % items.length),
                  itemBuilder: (context, page) {
                    final package = items[page % items.length];
                    return _PromotionSlide(package: package);
                  },
                ),
              ),
              SizedBox(
                height: 34,
                child: Row(
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: List.generate(
                    items.length,
                    (index) => AnimatedContainer(
                      duration: const Duration(milliseconds: 220),
                      width: index == activePage ? 18 : 6,
                      height: 6,
                      margin: const EdgeInsets.symmetric(horizontal: 3),
                      decoration: BoxDecoration(
                        color: index == activePage
                            ? AppTheme.primary
                            : const Color(0xFFD9E3FF),
                        borderRadius: BorderRadius.circular(8),
                      ),
                    ),
                  ),
                ),
              ),
            ],
          );
        },
      ),
    );
  }
}

class _PromotionSlide extends StatelessWidget {
  const _PromotionSlide({required this.package});

  final MembershipPackageModel package;

  @override
  Widget build(BuildContext context) => Material(
    color: const Color(0xFF182235),
    child: InkWell(
      onTap: () => Navigator.push(
        context,
        MaterialPageRoute(
          builder: (_) =>
              MembershipPackageDetailPage(pkg: package, isGuest: true),
        ),
      ),
      child: Stack(
        fit: StackFit.expand,
        children: [
          Image.asset(
            PackageArtwork.forPackage(package),
            fit: BoxFit.cover,
            errorBuilder: (_, _, _) => const ColoredBox(
              color: Color(0xFF182235),
              child: Center(
                child: Icon(
                  Icons.fitness_center,
                  size: 64,
                  color: Colors.white24,
                ),
              ),
            ),
          ),
          const DecoratedBox(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.centerLeft,
                end: Alignment.centerRight,
                colors: [Color(0xD90A1424), Color(0x220A1424)],
              ),
            ),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 16, 16, 14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 9,
                    vertical: 5,
                  ),
                  decoration: BoxDecoration(
                    color: AppTheme.primary,
                    borderRadius: BorderRadius.circular(18),
                  ),
                  child: Text(
                    package.packageCode,
                    style: const TextStyle(
                      color: Colors.white,
                      fontSize: 11,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
                const Spacer(),
                Text(
                  package.name,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    color: Colors.white,
                    fontSize: 19,
                    height: 1.15,
                    fontWeight: FontWeight.w800,
                  ),
                ),
                const SizedBox(height: 7),
                Row(
                  children: [
                    Text(
                      package.priceFormatted,
                      style: const TextStyle(
                        color: Color(0xFF7DEBFF),
                        fontSize: 16,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                    const Text(
                      '  •  ',
                      style: TextStyle(color: Colors.white70),
                    ),
                    Text(
                      package.durationLabel,
                      style: const TextStyle(
                        color: Colors.white,
                        fontSize: 13,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                    const Spacer(),
                    const Icon(
                      Icons.arrow_forward_rounded,
                      color: Colors.white,
                      size: 22,
                    ),
                  ],
                ),
              ],
            ),
          ),
        ],
      ),
    ),
  );
}

class _CarouselMessage extends StatelessWidget {
  const _CarouselMessage({required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => Center(child: child);
}
