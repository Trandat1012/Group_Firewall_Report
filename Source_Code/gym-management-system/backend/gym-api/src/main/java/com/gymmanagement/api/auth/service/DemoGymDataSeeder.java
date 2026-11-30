package com.gymmanagement.api.auth.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.booking.entity.PTAvailability;
import com.gymmanagement.api.booking.repository.PTAvailabilityRepository;
import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.membership.repository.MembershipPackageRepository;
import com.gymmanagement.api.trainer.entity.Trainer;
import com.gymmanagement.api.trainer.repository.TrainerRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"local", "dev"})
@ConditionalOnProperty(name = "auth.demo-seed.enabled", havingValue = "true")
@Order(2)
public class DemoGymDataSeeder implements ApplicationRunner {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private final AppUserRepository users;
    private final MemberRepository members;
    private final TrainerRepository trainers;
    private final MembershipPackageRepository packages;
    private final MemberSubscriptionRepository subscriptions;
    private final PTAvailabilityRepository availabilities;

    public DemoGymDataSeeder(AppUserRepository users, MemberRepository members, TrainerRepository trainers,
            MembershipPackageRepository packages, MemberSubscriptionRepository subscriptions,
            PTAvailabilityRepository availabilities) {
        this.users = users;
        this.members = members;
        this.trainers = trainers;
        this.packages = packages;
        this.subscriptions = subscriptions;
        this.availabilities = availabilities;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppUser admin = users.findByPhone("admin").orElseThrow();
        AppUser trainerAccount = users.findByPhone("0900000002").orElseThrow();
        AppUser memberAccount = users.findByPhone("0900000001").orElseThrow();

        Trainer trainer = trainers.findByAccountId(trainerAccount.getId()).orElseGet(() -> {
            Trainer value = new Trainer(trainerAccount, "PT-DEMO-01", LocalDate.now().minusYears(3),
                    "Tăng cơ, giảm mỡ", 5, "NASM Certified Personal Trainer",
                    "Đồng hành cùng hội viên xây dựng thói quen tập luyện bền vững.");
            value.setAvatarUrl("https://images.unsplash.com/photo-1571019613454-1cb2f99b2d8b?w=400");
            return trainers.save(value);
        });

        Member member = members.findByAccountId(memberAccount.getId()).orElseGet(() ->
                members.save(new Member("Hội viên Demo", memberAccount.getPhone(), memberAccount.getEmail(),
                        LocalDate.of(1998, 5, 20), Gender.MALE, null, "TP. Hồ Chí Minh", null, memberAccount)));

        MembershipPackage standardPackage = seedPackage("STANDARD-3M", "Gói 3 tháng - Standard",
                "Khởi đầu hiệu quả trong 3 tháng với toàn bộ thiết bị và 10 buổi tập cá nhân cùng PT.",
                90, "4990000", 10, admin);
        MembershipPackage premiumPackage = seedPackage("PREMIUM-6M", "Gói 6 tháng - Premium",
                "Duy trì mục tiêu dài hạn trong 6 tháng với toàn bộ tiện ích và 60 buổi tập cá nhân cùng PT.",
                180, "10990000", 60, admin);
        seedPackage("VIP-12M", "Gói 12 tháng - VIP Member",
                "Trải nghiệm hội viên cao cấp trọn năm với đầy đủ tiện ích và 120 buổi tập cá nhân cùng PT.",
                365, "19990000", 120, admin);

        migrateAndDeleteLegacyPackage("TEST", standardPackage);
        migrateAndDeleteLegacyPackage("PT-DEMO", premiumPackage);

        if (subscriptions.findByMemberIdOrderByStartDateDesc(member.getId()).isEmpty()) {
            subscriptions.save(new MemberSubscription(member, premiumPackage, admin,
                    LocalDate.now(), LocalDate.now().plusDays(180)));
        }

        LocalDate today = LocalDate.now(VIETNAM);
        for (int day = 1; day <= 28; day++) {
            LocalDate date = today.plusDays(day);
            if (date.getDayOfWeek().getValue() <= 6) {
                for (LocalTime time : List.of(LocalTime.of(7, 0), LocalTime.of(9, 0),
                        LocalTime.of(17, 0), LocalTime.of(19, 0))) {
                    var startAt = date.atTime(time).atZone(VIETNAM).toInstant();
                    if (!availabilities.existsByTrainerIdAndStartAt(trainer.getId(), startAt)) {
                        availabilities.save(new PTAvailability(trainer, startAt));
                    }
                }
            }
        }
    }

    private MembershipPackage seedPackage(String code, String name, String description,
            int durationDays, String price, int ptSessions, AppUser admin) {
        return packages.findByPackageCode(code)
                .map(existing -> {
                    existing.updateDetails(code, name, description, durationDays,
                            new BigDecimal(price), ptSessions);
                    return existing;
                })
                .orElseGet(() -> packages.save(new MembershipPackage(code, name, description,
                        durationDays, new BigDecimal(price), ptSessions, admin)));
    }

    private void migrateAndDeleteLegacyPackage(String code, MembershipPackage replacement) {
        packages.findByPackageCode(code).ifPresent(legacyPackage -> {
            List<MemberSubscription> legacySubscriptions =
                    subscriptions.findByMembershipPackageId(legacyPackage.getId());
            legacySubscriptions.forEach(subscription -> subscription.replacePackage(replacement));
            subscriptions.saveAll(legacySubscriptions);
            subscriptions.flush();
            packages.delete(legacyPackage);
            packages.flush();
        });
    }
}
