package com.gymmanagement.api.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import com.gymmanagement.api.attendance.entity.CheckInRecord;
import com.gymmanagement.api.attendance.repository.CheckInRecordRepository;
import com.gymmanagement.api.attendance.service.CheckInService;
import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.booking.entity.Booking;
import com.gymmanagement.api.booking.entity.PTAvailability;
import com.gymmanagement.api.booking.entity.Review;
import com.gymmanagement.api.booking.entity.TrainingSession;
import com.gymmanagement.api.booking.repository.BookingRepository;
import com.gymmanagement.api.booking.repository.PTAvailabilityRepository;
import com.gymmanagement.api.booking.repository.ReviewRepository;
import com.gymmanagement.api.booking.repository.TrainingSessionRepository;
import com.gymmanagement.api.booking.service.TrainerReviewService;
import com.gymmanagement.api.booking.service.TrainingHistoryService;
import com.gymmanagement.api.measurement.entity.BodyMeasurement;
import com.gymmanagement.api.measurement.repository.BodyMeasurementRepository;
import com.gymmanagement.api.measurement.service.BodyMeasurementService;
import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.member.service.MemberService;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.membership.repository.MembershipPackageRepository;
import com.gymmanagement.api.shared.cache.AdminLookupCache;
import com.gymmanagement.api.staff.entity.Receptionist;
import com.gymmanagement.api.staff.repository.ReceptionistRepository;
import com.gymmanagement.api.trainer.entity.Trainer;
import com.gymmanagement.api.trainer.repository.TrainerRepository;
import com.gymmanagement.api.trainer.service.TrainerService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:nplus1test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "auth.demo-seed.enabled=false",
        "auth.bootstrap-admin.enabled=false"
})
class AdminQueryPerformanceTest {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired EntityManager entityManager;
    @Autowired EntityManagerFactory entityManagerFactory;

    @Autowired TrainerService trainerService;
    @Autowired TrainingHistoryService trainingHistoryService;
    @Autowired TrainerReviewService trainerReviewService;
    @Autowired CheckInService checkInService;
    @Autowired BodyMeasurementService bodyMeasurementService;
    @Autowired MemberService memberService;
    @Autowired GymApiMemberClient adminClient;
    @Autowired AdminLookupCache lookupCache;

    @Autowired AppUserRepository userRepository;
    @Autowired TrainerRepository trainerRepository;
    @Autowired ReceptionistRepository receptionistRepository;
    @Autowired MemberRepository memberRepository;
    @Autowired MembershipPackageRepository packageRepository;
    @Autowired MemberSubscriptionRepository subscriptionRepository;
    @Autowired PTAvailabilityRepository availabilityRepository;
    @Autowired BookingRepository bookingRepository;
    @Autowired TrainingSessionRepository sessionRepository;
    @Autowired ReviewRepository reviewRepository;
    @Autowired CheckInRecordRepository checkInRepository;
    @Autowired BodyMeasurementRepository measurementRepository;

    private Statistics stats;
    private Member sampleMember;
    private AppUser adminAccount;
    private LocalDate today;

    @BeforeEach
    void setUp() {
        stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        today = LocalDate.now(VIETNAM);
        lookupCache.clearAll();
        seedDataset();
        entityManager.flush();
        entityManager.clear();
        stats.clear();
    }

    @Test
    void trainerListExecutesConstantQueriesRegardlessOfTrainerCount() {
        stats.clear();
        var trainers = trainerService.findAll();

        assertThat(trainers).hasSize(8);
        assertThat(trainers).anyMatch(t -> t.reviewCount() > 0 && t.averageRating() > 0);
        // Trước đây tốn 1 + 2*8 = 17 câu SQL; nay khóa cứng tối đa 2 câu SQL (O(1))
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }

    @Test
    void trainingHistoryExecutesConstantQueriesAndSupportsFiltering() {
        stats.clear();
        var history = trainingHistoryService.findAll(null, null, null, null, null);

        assertThat(history.sessions()).hasSize(12);
        // Trước đây tốn 1 + 2*12 = 25 câu SQL; nay cố định tối đa 3 câu SQL (O(1))
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(3);

        entityManager.clear();
        stats.clear();
        var filtered = trainingHistoryService.findAll("Hội Viên 1", null, null, null, null);
        assertThat(filtered.sessions()).isNotEmpty();
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(3);
    }

    @Test
    void memberDetailCheckInsAndMeasurementsAvoidNPlusOne() {
        stats.clear();
        var checkIns = checkInService.findByMember(sampleMember.getId());
        assertThat(checkIns).hasSizeGreaterThanOrEqualTo(6);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

        entityManager.clear();
        stats.clear();
        var measurements = bodyMeasurementService.findByMember(sampleMember.getId());
        assertThat(measurements).hasSize(6);
        assertThat(measurements).allMatch(m -> m.trainerName() != null && !m.trainerName().isBlank());
        // Trước đây tốn 1 + 2*6 = 13 câu SQL; nay chỉ đúng 1 câu JOIN FETCH
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void operationsDashboardAndHomeSummaryAvoidNPlusOne() {
        stats.clear();
        var summary = checkInService.getTodaySummaryStats(today);
        assertThat(summary.todayCheckIns()).isEqualTo(10);
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(4);

        entityManager.clear();
        stats.clear();
        var dashboard = checkInService.getOperationsDashboard(today, null, null, null);
        assertThat(dashboard.logs()).hasSize(10);
        assertThat(dashboard.logs()).allMatch(item -> item.performedByName() != null && !item.performedByName().isBlank());
        // 1 câu CheckInRecord (JOIN FETCH member, package, performedBy.account) + 1 câu TrainerCheckInRecord
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }

    @Test
    void trainerReviewsAndMemberListAvoidNPlusOne() {
        stats.clear();
        var reviews = trainerReviewService.findAll(null, null, null);
        assertThat(reviews.reviews()).hasSize(8);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

        entityManager.clear();
        stats.clear();
        var memberPage = memberService.findAll(null, null, null, PageRequest.of(0, 15));
        assertThat(memberPage.getContent()).hasSize(8);
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(3);
    }

    @Test
    void adminInProcessFacadeWorksWithoutHttpLoopback() {
        var principal = new GymApiPrincipal(
                adminAccount.getId().toString(),
                "Admin Perf",
                adminAccount.getPhone(),
                adminAccount.getEmail(),
                "ADMIN",
                "in-process",
                "in-process");

        stats.clear();
        var trainers = adminClient.findTrainers(principal);
        var history = adminClient.getTrainingHistory(principal, null, null, null, null, null);
        var todayStats = adminClient.getTodayCheckInStats(principal);

        assertThat(trainers).hasSize(8);
        assertThat(history.sessions()).hasSize(12);
        assertThat(todayStats.todayCheckIns()).isEqualTo(10);
        // Không có bất kỳ câu query thừa nào vào app_users do JwtAuthenticationFilter lặp lại!
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(9);
    }

    @Test
    void scheduleAndReviewPagesExecuteSingleSqlQueryWithWarmTrainerDropdownCache() {
        var principal = new GymApiPrincipal(
                adminAccount.getId().toString(),
                "Admin Perf",
                adminAccount.getPhone(),
                adminAccount.getEmail(),
                "ADMIN",
                "in-process",
                "in-process");

        // Lần 1: nạp ấm cache dropdown TrainerOption (1 câu SQL mỏng 4 cột)
        stats.clear();
        var optionsFirst = adminClient.findTrainerOptions(principal);
        assertThat(optionsFirst).hasSize(8);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

        // Chuyển sang tab Xem Lịch PT: dropdown lấy từ RAM (0 SQL) + Slim Projection Lịch PT (đúng 1 SQL)
        entityManager.clear();
        stats.clear();
        var optionsOnScheduleTab = adminClient.findTrainerOptions(principal);
        var weeklySchedule = adminClient.weeklySchedule(principal, today.minusDays(2).toString(), null, null, null);
        assertThat(optionsOnScheduleTab).hasSize(8);
        assertThat(weeklySchedule).isNotNull();
        assertThat(weeklySchedule.totalBookings()).isGreaterThan(0);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

        // Chuyển sang tab Xem Đánh Giá PT: dropdown lấy từ RAM (0 SQL) + Slim Projection Review (đúng 1 SQL)
        entityManager.clear();
        stats.clear();
        var optionsOnReviewTab = adminClient.findTrainerOptions(principal);
        var reviews = adminClient.getTrainerReviews(principal, null, null, null);
        assertThat(optionsOnReviewTab).hasSize(8);
        assertThat(reviews.reviews()).hasSize(8);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

        // Khi cập nhật trạng thái PT -> cache tự động evict ngay lập tức
        adminClient.updateTrainerActiveStatus(principal, optionsFirst.get(0).id(), false);
        entityManager.flush();
        entityManager.clear();
        var refreshedOptions = adminClient.findTrainerOptions(principal);
        assertThat(refreshedOptions).anyMatch(opt -> !opt.active());
    }

    private void seedDataset() {
        adminAccount = new AppUser("0990000000", "admin.perf@gym.local", "hash", UserRole.ADMIN, false);
        adminAccount.setDisplayName("Admin Perf");
        userRepository.save(adminAccount);

        List<Receptionist> receptionists = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            AppUser recAcc = new AppUser("099100000" + i, "rec" + i + "@gym.local", "hash", UserRole.RECEPTIONIST, false);
            recAcc.setDisplayName("Lễ Tân " + i);
            userRepository.save(recAcc);
            receptionists.add(receptionistRepository.save(
                    new Receptionist(recAcc, "LT-PERF0" + i, today.minusMonths(6), "Ca sáng")));
        }

        List<Trainer> trainers = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            AppUser trAcc = new AppUser("099200000" + i, "pt" + i + "@gym.local", "hash", UserRole.TRAINER, false);
            trAcc.setDisplayName("Huấn Luyện Viên " + i);
            userRepository.save(trAcc);
            trainers.add(trainerRepository.save(new Trainer(
                    trAcc, "PT-PERF0" + i, today.minusYears(1), "Fitness & Strength", 4, "ISSA", "Bio " + i)));
        }

        MembershipPackage pkgA = packageRepository.save(new MembershipPackage(
                "PKG-PERF-A", "Gói VIP 12 Tháng", "Gói cao cấp", 365, new BigDecimal("6000000"), 20, adminAccount));
        MembershipPackage pkgB = packageRepository.save(new MembershipPackage(
                "PKG-PERF-B", "Gói Cơ Bản 3 Tháng", "Gói tiêu chuẩn", 90, new BigDecimal("1800000"), 10, adminAccount));

        List<Member> members = new ArrayList<>();
        List<MemberSubscription> subscriptions = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            AppUser memAcc = new AppUser("099300000" + i, "mem" + i + "@gym.local", "hash", UserRole.MEMBER, false);
            memAcc.setDisplayName("Hội Viên " + i);
            userRepository.save(memAcc);

            Member m = memberRepository.save(new Member(
                    "Hội Viên " + i,
                    memAcc.getPhone(),
                    memAcc.getEmail(),
                    LocalDate.of(1998, 5, 10),
                    Gender.MALE,
                    "07909800000" + i,
                    "Quận 1, TP.HCM",
                    null,
                    memAcc));
            MembershipPackage chosenPkg = (i % 2 == 0) ? pkgA : pkgB;
            MemberSubscription sub = subscriptionRepository.save(new MemberSubscription(
                    m, chosenPkg, adminAccount, today.minusDays(15), today.plusDays(chosenPkg.getDurationDays()), SubscriptionStatus.ACTIVE));
            m.setMembershipEndDate(sub.getEndDate());
            members.add(m);
            subscriptions.add(sub);
        }
        sampleMember = members.get(0);

        Instant baseStart = today.atStartOfDay(VIETNAM).plusHours(8).toInstant();

        // Tạo 12 Booking (8 COMPLETED kèm Session + Review, 4 CONFIRMED)
        for (int i = 0; i < 12; i++) {
            Trainer trainer = trainers.get(i % trainers.size());
            Member member = members.get(i % members.size());
            MemberSubscription sub = subscriptions.get(i % subscriptions.size());
            Instant slotStart = baseStart.minus(i + 1, ChronoUnit.DAYS).plus(i % 5, ChronoUnit.HOURS);

            PTAvailability slot = availabilityRepository.save(new PTAvailability(trainer, slotStart));
            Booking booking = bookingRepository.save(new Booking(member, trainer, sub, slot, "Ghi chú #" + i));
            booking.confirm(slotStart.minus(2, ChronoUnit.HOURS));

            if (i < 8) {
                TrainingSession session = new TrainingSession(booking);
                session.start(slotStart);
                session.complete("Hoàn thành giáo án #" + i, slotStart.plus(55, ChronoUnit.MINUTES));
                sessionRepository.save(session);
                bookingRepository.save(booking);
                reviewRepository.save(new Review(booking, (i % 5) + 1, "Đánh giá buổi tập #" + i));
            } else {
                bookingRepository.save(booking);
            }
        }

        // Tạo 6 Check-in lịch sử cho sampleMember và 10 Check-in hôm nay do nhiều lễ tân thực hiện
        Instant todayNoon = today.atStartOfDay(VIETNAM).plusHours(9).toInstant();
        for (int i = 0; i < 6; i++) {
            Instant checkInAt = (i < 2)
                    ? todayNoon.plus(i * 15L, ChronoUnit.MINUTES)
                    : todayNoon.minus(i, ChronoUnit.DAYS);
            CheckInRecord rec = new CheckInRecord(
                    sampleMember,
                    subscriptions.get(0),
                    receptionists.get(i % receptionists.size()),
                    "Check-in tại quầy #" + i,
                    "Cổng chính (Turnstile A)",
                    "Tầng 1 - Khu Cardio & Máy tập",
                    checkInAt);
            if (i >= 2) {
                rec.checkOut(checkInAt.plus(1, ChronoUnit.HOURS));
            }
            checkInRepository.save(rec);
        }
        for (int i = 0; i < 8; i++) {
            Member m = members.get((i + 1) % members.size());
            MemberSubscription sub = subscriptions.get((i + 1) % subscriptions.size());
            checkInRepository.save(new CheckInRecord(
                    m,
                    sub,
                    receptionists.get(i % receptionists.size()),
                    "Check-in hôm nay #" + i,
                    "Quầy lễ tân",
                    "Khu vực lễ tân",
                    todayNoon.plus((i + 2) * 5L, ChronoUnit.MINUTES)));
        }

        // Tạo 6 BodyMeasurement cho sampleMember bởi 6 PT khác nhau
        for (int i = 0; i < 6; i++) {
            measurementRepository.save(new BodyMeasurement(
                    sampleMember,
                    trainers.get(i),
                    null,
                    todayNoon.minus(i, ChronoUnit.DAYS),
                    new BigDecimal("70.50"),
                    new BigDecimal("18.20"),
                    new BigDecimal("32.10"),
                    new BigDecimal("58.00"),
                    new BigDecimal("16.50"),
                    "Đo định kỳ #" + i));
        }
    }
}
