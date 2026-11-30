package com.gymmanagement.api.admin.member;

import com.gymmanagement.api.admin.security.GymApiPrincipal;
import com.gymmanagement.api.attendance.dto.OperationsDtos.LiveCheckInItem;
import com.gymmanagement.api.attendance.dto.OperationsDtos.ManualCheckInRequest;
import com.gymmanagement.api.attendance.dto.OperationsDtos.MonthlyTrainingReportResponse;
import com.gymmanagement.api.attendance.dto.OperationsDtos.OperationalStatsResponse;
import com.gymmanagement.api.attendance.dto.OperationsDtos.OperationsDashboardResponse;
import com.gymmanagement.api.attendance.service.CheckInService;
import com.gymmanagement.api.attendance.service.QRCodeService;
import com.gymmanagement.api.attendance.service.TrainingReportService;
import com.gymmanagement.api.auth.dto.ChangePasswordRequest;
import com.gymmanagement.api.auth.service.AuthService;
import com.gymmanagement.api.auth.service.AuthenticationFailedException;
import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleDetailResponse;
import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleResponse;
import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewItem;
import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewResponse;
import com.gymmanagement.api.booking.dto.TrainingHistoryDtos.TrainingHistoryResponse;
import com.gymmanagement.api.booking.entity.BookingStatus;
import com.gymmanagement.api.booking.service.ScheduleService;
import com.gymmanagement.api.booking.service.TrainerReviewService;
import com.gymmanagement.api.booking.service.TrainingHistoryService;
import com.gymmanagement.api.measurement.service.BodyMeasurementService;
import com.gymmanagement.api.member.dto.CreateMemberRequest;
import com.gymmanagement.api.member.dto.MemberResponse;
import com.gymmanagement.api.member.dto.UpdateMemberRequest;
import com.gymmanagement.api.member.entity.AccountStatus;
import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.MembershipStatus;
import com.gymmanagement.api.member.service.MemberService;
import com.gymmanagement.api.membership.dto.CreateSubscriptionRequest;
import com.gymmanagement.api.membership.dto.MemberSubscriptionResponse;
import com.gymmanagement.api.membership.dto.MembershipPackageRequest;
import com.gymmanagement.api.membership.dto.MembershipPackageResponse;
import com.gymmanagement.api.membership.dto.MembershipPackageStatusRequest;
import com.gymmanagement.api.membership.entity.PackageStatus;
import com.gymmanagement.api.membership.service.MemberHoldRequestService;
import com.gymmanagement.api.membership.service.MemberSubscriptionService;
import com.gymmanagement.api.membership.service.MembershipPackageService;
import com.gymmanagement.api.payment.dto.RevenueReportResponse;
import com.gymmanagement.api.payment.service.RevenueReportService;
import com.gymmanagement.api.shared.exception.DuplicateResourceException;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.AccountOperationResponse;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.ProfileRequest;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.ReceptionistPage;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.ReceptionistResponse;
import com.gymmanagement.api.staff.service.ReceptionistService;
import com.gymmanagement.api.trainer.dto.TrainerDtos.CreateTrainerRequest;
import com.gymmanagement.api.trainer.dto.TrainerDtos.TrainerResponse;
import com.gymmanagement.api.trainer.dto.TrainerDtos.UpdateTrainerRequest;
import com.gymmanagement.api.trainer.service.TrainerService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class GymApiMemberClient {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final MemberService memberService;
    private final MemberSubscriptionService subscriptionService;
    private final MemberHoldRequestService holdRequestService;
    private final MembershipPackageService packageService;
    private final TrainerService trainerService;
    private final ScheduleService scheduleService;
    private final TrainingHistoryService trainingHistoryService;
    private final TrainerReviewService trainerReviewService;
    private final CheckInService checkInService;
    private final TrainingReportService trainingReportService;
    private final QRCodeService qrCodeService;
    private final BodyMeasurementService measurementService;
    private final RevenueReportService revenueReportService;
    private final ReceptionistService receptionistService;
    private final AuthService authService;
    private final Validator validator;

    public GymApiMemberClient(
            MemberService memberService,
            MemberSubscriptionService subscriptionService,
            MemberHoldRequestService holdRequestService,
            MembershipPackageService packageService,
            TrainerService trainerService,
            ScheduleService scheduleService,
            TrainingHistoryService trainingHistoryService,
            TrainerReviewService trainerReviewService,
            CheckInService checkInService,
            TrainingReportService trainingReportService,
            QRCodeService qrCodeService,
            BodyMeasurementService measurementService,
            RevenueReportService revenueReportService,
            ReceptionistService receptionistService,
            AuthService authService,
            Validator validator) {
        this.memberService = memberService;
        this.subscriptionService = subscriptionService;
        this.holdRequestService = holdRequestService;
        this.packageService = packageService;
        this.trainerService = trainerService;
        this.scheduleService = scheduleService;
        this.trainingHistoryService = trainingHistoryService;
        this.trainerReviewService = trainerReviewService;
        this.checkInService = checkInService;
        this.trainingReportService = trainingReportService;
        this.qrCodeService = qrCodeService;
        this.measurementService = measurementService;
        this.revenueReportService = revenueReportService;
        this.receptionistService = receptionistService;
        this.authService = authService;
        this.validator = validator;
    }

    public MemberPage findAll(
            GymApiPrincipal principal,
            String query,
            String accountStatus,
            String membershipStatus,
            int page) {
        return findAll(principal, query, accountStatus, membershipStatus, page, 15);
    }

    public MemberPage findAll(
            GymApiPrincipal principal,
            String query,
            String accountStatus,
            String membershipStatus,
            int page,
            int size) {
        return execute(() -> {
            AccountStatus accStatus = parseEnum(AccountStatus.class, accountStatus, "Trạng thái tài khoản không hợp lệ");
            MembershipStatus memStatus = parseEnum(MembershipStatus.class, membershipStatus, "Trạng thái gói tập không hợp lệ");
            int safeSize = Math.min(Math.max(size, 1), 100);
            Page<MemberResponse> result = memberService.findAll(
                    cleanNullable(query),
                    accStatus,
                    memStatus,
                    PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
            return new MemberPage(
                    result.getContent().stream().map(this::toMemberView).toList(),
                    result.getNumber(),
                    result.getTotalPages(),
                    result.getTotalElements(),
                    result.isFirst(),
                    result.isLast());
        });
    }

    public MemberView findById(GymApiPrincipal principal, String memberId) {
        return execute(() -> toMemberView(
                memberService.findById(parseUuid(memberId, "Mã hội viên không hợp lệ"))));
    }

    public MemberView create(GymApiPrincipal principal, MemberPayload payload) {
        return execute(() -> {
            CreateMemberRequest request = validated(new CreateMemberRequest(
                    payload.fullName(),
                    payload.phone(),
                    payload.email(),
                    payload.birthDate(),
                    parseEnum(Gender.class, payload.gender(), "Giới tính không hợp lệ"),
                    payload.citizenId(),
                    payload.address(),
                    payload.avatarUrl()));
            return toMemberView(memberService.createMember(request));
        });
    }

    public MemberView update(GymApiPrincipal principal, String memberId, MemberPayload payload) {
        return execute(() -> {
            UUID id = parseUuid(memberId, "Mã hội viên không hợp lệ");
            UpdateMemberRequest request = validated(new UpdateMemberRequest(
                    payload.fullName(),
                    payload.phone(),
                    payload.email(),
                    payload.birthDate(),
                    parseEnum(Gender.class, payload.gender(), "Giới tính không hợp lệ"),
                    payload.citizenId(),
                    payload.address(),
                    payload.avatarUrl(),
                    payload.notes()));
            return toMemberView(memberService.updateMember(id, request));
        });
    }

    public MemberView updateActiveStatus(GymApiPrincipal principal, String memberId, boolean active) {
        return execute(() -> toMemberView(
                memberService.updateActiveStatus(parseUuid(memberId, "Mã hội viên không hợp lệ"), active)));
    }

    public List<SubscriptionView> findSubscriptions(GymApiPrincipal principal, String memberId) {
        return execute(() -> subscriptionService
                .findAllByMember(parseUuid(memberId, "Mã hội viên không hợp lệ"))
                .stream()
                .map(this::toSubscriptionView)
                .toList());
    }

    public SubscriptionView createSubscription(
            GymApiPrincipal principal, String memberId, CreateSubscriptionPayload payload) {
        return execute(() -> {
            UUID memberUuid = parseUuid(memberId, "Mã hội viên không hợp lệ");
            UUID packageUuid = parseUuid(payload.packageId(), "Mã gói tập không hợp lệ");
            CreateSubscriptionRequest req = validated(
                    new CreateSubscriptionRequest(packageUuid, payload.startDate()));
            MemberSubscriptionResponse created = subscriptionService.createSubscription(
                    memberUuid, req.packageId(), req.startDate(), principalUuid(principal));
            return toSubscriptionView(created);
        });
    }

    public void endHoldEarly(GymApiPrincipal principal, String memberId) {
        runExecute(() -> holdRequestService.endHoldEarly(parseUuid(memberId, "Mã hội viên không hợp lệ")));
    }

    public List<CheckInView> findCheckIns(GymApiPrincipal principal, String memberId) {
        return execute(() -> checkInService
                .findByMember(parseUuid(memberId, "Mã hội viên không hợp lệ"))
                .stream()
                .map(r -> new CheckInView(
                        r.id().toString(),
                        r.checkInTime(),
                        r.checkOutTime(),
                        r.method() == null ? null : r.method().name(),
                        r.manualReason(),
                        r.packageName()))
                .toList());
    }

    public List<MeasurementView> findMeasurements(GymApiPrincipal principal, String memberId) {
        return execute(() -> measurementService
                .findByMember(parseUuid(memberId, "Mã hội viên không hợp lệ"))
                .stream()
                .map(m -> new MeasurementView(
                        m.id().toString(),
                        m.measuredAt(),
                        m.weightKg(),
                        m.bodyFatPercent(),
                        m.muscleMassKg(),
                        m.bodyWaterPercent(),
                        m.proteinPercent(),
                        m.note(),
                        m.trainerName()))
                .toList());
    }

    public List<PackageView> findPackages(GymApiPrincipal principal) {
        return execute(() -> packageService.findAll().stream()
                .map(this::toPackageView)
                .toList());
    }

    public PackageView createPackage(GymApiPrincipal principal, PackagePayload payload) {
        return execute(() -> {
            MembershipPackageRequest req = validated(new MembershipPackageRequest(
                    payload.packageCode(),
                    payload.name(),
                    payload.description(),
                    payload.durationDays() == null ? 0 : payload.durationDays(),
                    payload.price(),
                    payload.ptSessionsIncluded() == null ? 0 : payload.ptSessionsIncluded()));
            return toPackageView(packageService.create(req, principalUuid(principal)));
        });
    }

    public MemberView updateLockedStatus(GymApiPrincipal principal, String memberId, boolean locked) {
        return execute(() -> toMemberView(
                memberService.updateLockedStatus(parseUuid(memberId, "Mã hội viên không hợp lệ"), locked)));
    }

    public List<MemberView> findByPhone(GymApiPrincipal principal, String phone) {
        return execute(() -> memberService.findByPhonePrefix(phone).stream()
                .map(this::toMemberView)
                .toList());
    }

    public PackageView findPackage(GymApiPrincipal principal, String packageId) {
        return execute(() -> toPackageView(
                packageService.findById(parseUuid(packageId, "Mã gói tập không hợp lệ"))));
    }

    public PackageView updatePackage(GymApiPrincipal principal, String packageId, PackagePayload payload) {
        return execute(() -> {
            UUID id = parseUuid(packageId, "Mã gói tập không hợp lệ");
            MembershipPackageRequest req = validated(new MembershipPackageRequest(
                    payload.packageCode(),
                    payload.name(),
                    payload.description(),
                    payload.durationDays() == null ? 0 : payload.durationDays(),
                    payload.price(),
                    payload.ptSessionsIncluded() == null ? 0 : payload.ptSessionsIncluded()));
            return toPackageView(packageService.update(id, req));
        });
    }

    public PackageView updatePackageStatus(
            GymApiPrincipal principal, String packageId, PackageStatusPayload payload) {
        return execute(() -> {
            UUID id = parseUuid(packageId, "Mã gói tập không hợp lệ");
            PackageStatus status = parseEnum(PackageStatus.class, payload.status(), "Trạng thái gói tập không hợp lệ");
            MembershipPackageStatusRequest req = validated(new MembershipPackageStatusRequest(status));
            return toPackageView(packageService.updateStatus(id, req));
        });
    }

    public List<TrainerView> findTrainers(GymApiPrincipal principal) {
        return execute(() -> trainerService.findAll().stream()
                .map(this::toTrainerView)
                .toList());
    }

    public List<TrainerOptionView> findTrainerOptions(GymApiPrincipal principal) {
        return execute(() -> trainerService.findAllOptions().stream()
                .map(t -> new TrainerOptionView(t.id().toString(), t.fullName(), t.employeeCode(), t.active()))
                .toList());
    }

    public TrainerView findTrainer(GymApiPrincipal principal, String trainerId) {
        return execute(() -> toTrainerView(
                trainerService.findById(parseUuid(trainerId, "Mã huấn luyện viên không hợp lệ"))));
    }

    public TrainerView createTrainer(GymApiPrincipal principal, TrainerPayload payload) {
        return execute(() -> {
            CreateTrainerRequest req = validated(new CreateTrainerRequest(
                    payload.fullName(),
                    payload.phone(),
                    payload.email(),
                    payload.employeeCode(),
                    payload.hireDate(),
                    payload.specialization(),
                    payload.experienceYears(),
                    payload.certificate(),
                    payload.biography(),
                    payload.avatarUrl()));
            return toTrainerView(trainerService.create(req));
        });
    }

    public TrainerView updateTrainer(GymApiPrincipal principal, String trainerId, TrainerPayload payload) {
        return execute(() -> {
            UUID id = parseUuid(trainerId, "Mã huấn luyện viên không hợp lệ");
            UpdateTrainerRequest req = validated(new UpdateTrainerRequest(
                    payload.fullName(),
                    payload.phone(),
                    payload.email(),
                    payload.employeeCode(),
                    payload.hireDate(),
                    payload.specialization(),
                    payload.experienceYears(),
                    payload.certificate(),
                    payload.biography(),
                    payload.avatarUrl()));
            return toTrainerView(trainerService.update(id, req));
        });
    }

    public TrainerView updateTrainerActiveStatus(GymApiPrincipal principal, String trainerId, boolean active) {
        return execute(() -> toTrainerView(
                trainerService.updateActiveStatus(parseUuid(trainerId, "Mã huấn luyện viên không hợp lệ"), active)));
    }

    public ScheduleView weeklySchedule(GymApiPrincipal principal, String date, String trainerId, String status) {
        return weeklySchedule(principal, date, null, trainerId, status);
    }

    public ScheduleView weeklySchedule(
            GymApiPrincipal principal, String date, String keyword, String trainerId, String status) {
        return execute(() -> {
            LocalDate target = parseOptionalDate(date, LocalDate.now(VIETNAM));
            return toScheduleView(scheduleService.weeklySchedule(
                    target, cleanNullable(keyword), cleanNullable(trainerId), cleanNullable(status)));
        });
    }

    public ScheduleView dailySchedule(GymApiPrincipal principal, String date, String trainerId, String status) {
        return dailySchedule(principal, date, null, trainerId, status);
    }

    public ScheduleView dailySchedule(
            GymApiPrincipal principal, String date, String keyword, String trainerId, String status) {
        return execute(() -> {
            LocalDate target = parseOptionalDate(date, LocalDate.now(VIETNAM));
            return toScheduleView(scheduleService.dailySchedule(
                    target, cleanNullable(keyword), cleanNullable(trainerId), cleanNullable(status)));
        });
    }

    public ScheduleView rangeSchedule(
            GymApiPrincipal principal, String fromDate, String toDate,
            String keyword, String trainerId, String status) {
        return execute(() -> toScheduleView(scheduleService.rangeSchedule(
                parseOptionalDate(fromDate, null),
                parseOptionalDate(toDate, null),
                cleanNullable(keyword),
                cleanNullable(trainerId),
                cleanNullable(status))));
    }

    public ScheduleDetailView getScheduleDetail(GymApiPrincipal principal, String bookingId) {
        return execute(() -> {
            UUID id = parseUuid(bookingId, "Mã lịch PT không hợp lệ");
            ScheduleDetailResponse d = scheduleService.getBookingDetail(id);
            return new ScheduleDetailView(
                    d.bookingId(),
                    d.bookingCode(),
                    d.memberId(),
                    d.memberName(),
                    d.memberCode(),
                    d.memberPhone(),
                    d.memberAvatarUrl(),
                    d.trainerId(),
                    d.trainerName(),
                    d.trainerCode(),
                    d.trainerPhone(),
                    d.trainerAvatarUrl(),
                    d.trainingDate(),
                    d.startTime(),
                    d.endTime(),
                    d.status(),
                    d.statusLabel(),
                    d.statusCss(),
                    d.bookedAt(),
                    d.confirmedAt(),
                    d.cancelledAt(),
                    d.cancelReason(),
                    d.rejectedInsteadOfCancelled());
        });
    }

    public OperationalStatsView getTodayCheckInStats(GymApiPrincipal principal) {
        return execute(() -> toOperationalStatsView(
                checkInService.getTodaySummaryStats(LocalDate.now(VIETNAM))));
    }

    public OperationsDashboardView getOperationsDashboard(
            GymApiPrincipal principal,
            String date,
            String gate,
            String status,
            String query) {
        return execute(() -> {
            LocalDate target = parseOptionalDate(date, null);
            OperationsDashboardResponse res = checkInService.getOperationsDashboard(
                    target, cleanNullable(gate), cleanNullable(status), cleanNullable(query));
            return new OperationsDashboardView(
                    res.date(),
                    toOperationalStatsView(res.stats()),
                    res.gateTraffic().stream()
                            .map(g -> new GateTrafficView(
                                    g.gateName(), g.areaName(), g.currentInside(), g.totalToday(), g.percentage()))
                            .toList(),
                    res.hourlyTraffic().stream()
                            .map(h -> new HourlyTrafficView(h.timeSlot(), h.checkIns(), h.checkOuts()))
                            .toList(),
                    res.logs().stream().map(this::toLiveCheckInView).toList(),
                    res.timestamp());
        });
    }

    public TrainingHistoryView getTrainingHistory(
            GymApiPrincipal principal,
            String query,
            String trainerId,
            String status,
            String fromDate,
            String toDate) {
        return execute(() -> {
            UUID trainerUuid = (trainerId == null || trainerId.isBlank())
                    ? null : parseUuid(trainerId, "Mã huấn luyện viên không hợp lệ");
            BookingStatus bookingStatus = parseEnum(BookingStatus.class, status, "Trạng thái lịch tập không hợp lệ");
            LocalDate parsedFrom = parseOptionalDate(fromDate, null);
            LocalDate parsedTo = parseOptionalDate(toDate, null);
            Instant fromInstant = parsedFrom == null ? null : parsedFrom.atStartOfDay(VIETNAM).toInstant();
            Instant toInstant = parsedTo == null ? null : parsedTo.plusDays(1).atStartOfDay(VIETNAM).toInstant();

            TrainingHistoryResponse res = trainingHistoryService.findAll(
                    cleanNullable(query), trainerUuid, bookingStatus, fromInstant, toInstant);
            return new TrainingHistoryView(
                    res.sessions().stream()
                            .map(s -> new TrainingSessionHistoryView(
                                    s.bookingId(),
                                    s.scheduledStartAt(),
                                    s.scheduledEndAt(),
                                    s.memberId(),
                                    s.memberName(),
                                    s.memberPhone(),
                                    s.memberAvatarUrl(),
                                    s.trainerId(),
                                    s.trainerName(),
                                    s.trainerAvatarUrl(),
                                    s.packageName(),
                                    s.remainingPtSessions(),
                                    s.status(),
                                    s.statusLabel(),
                                    s.statusCss(),
                                    s.confirmedAt(),
                                    s.completedAt(),
                                    s.note()))
                            .toList(),
                    new TrainingHistoryStatsView(
                            res.stats().total(),
                            res.stats().confirmed(),
                            res.stats().completed(),
                            res.stats().cancelledOrRejected()));
        });
    }

    public MonthlyTrainingReportView getMonthlyTrainingReport(GymApiPrincipal principal, String month) {
        return execute(() -> {
            YearMonth selectedMonth = (month == null || month.isBlank()) ? null : YearMonth.parse(month.trim());
            MonthlyTrainingReportResponse res = trainingReportService.monthlyReport(selectedMonth);
            return new MonthlyTrainingReportView(
                    res.monthStart(),
                    res.totalCheckIns(),
                    res.activeMembers(),
                    res.averageVisitsPerMember(),
                    res.peakHourRange(),
                    res.peakHourCheckIns(),
                    res.dailyFrequency().stream()
                            .map(d -> new DailyTrainingFrequencyView(d.date(), d.label(), d.checkIns()))
                            .toList(),
                    res.hourlyFrequency().stream()
                            .map(h -> new HourlyTrainingFrequencyView(h.timeSlot(), h.checkIns(), h.percentage()))
                            .toList());
        });
    }

    public RevenueReportView getRevenueReport(
            GymApiPrincipal principal, String fromDate, String toDate, String packageId) {
        return execute(() -> {
            LocalDate today = LocalDate.now(VIETNAM);
            LocalDate effectiveFrom = parseOptionalDate(fromDate, YearMonth.from(today).atDay(1));
            LocalDate effectiveTo = parseOptionalDate(toDate, today);
            UUID pkgUuid = (packageId == null || packageId.isBlank())
                    ? null : parseUuid(packageId, "Mã gói tập không hợp lệ");
            RevenueReportResponse res = revenueReportService.report(effectiveFrom, effectiveTo, pkgUuid);
            return new RevenueReportView(
                    res.fromDate(),
                    res.toDate(),
                    res.totalRevenue(),
                    res.totalTransactions(),
                    res.averageTransaction(),
                    res.bestSellingPackage(),
                    res.bestSellingPackageRevenue(),
                    res.dailyRevenue().stream()
                            .map(d -> new DailyRevenueView(
                                    d.date(), d.label(), d.revenue(), d.transactionCount(), d.percentage()))
                            .toList(),
                    res.packageRevenue().stream()
                            .map(p -> new PackageRevenueView(
                                    p.packageId().toString(),
                                    p.packageName(),
                                    p.revenue(),
                                    p.transactionCount(),
                                    p.percentage()))
                            .toList());
        });
    }

    public TrainerReviewListView getTrainerReviews(
            GymApiPrincipal principal, String query, String trainerId, String rating) {
        return execute(() -> {
            UUID trainerUuid = (trainerId == null || trainerId.isBlank())
                    ? null : parseUuid(trainerId, "Mã huấn luyện viên không hợp lệ");
            Integer parsedRating = (rating == null || rating.isBlank()) ? null : Integer.valueOf(rating.trim());
            TrainerReviewResponse res = trainerReviewService.findAll(
                    cleanNullable(query), trainerUuid, parsedRating);
            return new TrainerReviewListView(
                    res.reviews().stream().map(this::toTrainerReviewView).toList(),
                    new TrainerReviewStatsView(
                            res.stats().totalReviews(),
                            res.stats().averageRating(),
                            res.stats().fiveStarReviews(),
                            res.stats().reviewsWithComment()));
        });
    }

    public TrainerReviewView getTrainerReview(GymApiPrincipal principal, String reviewId) {
        return execute(() -> toTrainerReviewView(
                trainerReviewService.findById(parseUuid(reviewId, "Mã đánh giá không hợp lệ"))));
    }

    public LiveCheckInView manualCheckIn(GymApiPrincipal principal, ManualCheckInPayload payload) {
        return execute(() -> {
            ManualCheckInRequest req = validated(new ManualCheckInRequest(
                    payload.memberIdentifier(), payload.gate(), payload.area(), payload.manualReason()));
            return toLiveCheckInView(checkInService.manualCheckIn(req, principalUuid(principal)));
        });
    }

    public AccessScanView scanAccessQr(GymApiPrincipal principal, AccessScanPayload payload) {
        String tokenHash = payload == null ? null : payload.token();
        String gate = payload == null ? null : payload.gate();
        if (tokenHash == null || tokenHash.isBlank()) {
            return new AccessScanView(false, "Token không hợp lệ", null, null, false, false);
        }
        try {
            QRCodeService.CheckInResult res = qrCodeService.processTurnstileCheckIn(tokenHash, gate);
            return new AccessScanView(
                    res.success(),
                    res.message(),
                    res.personName(),
                    res.personRole(),
                    res.isCheckOut(),
                    res.accessGranted());
        } catch (IllegalStateException | ResourceNotFoundException e) {
            return new AccessScanView(false, e.getMessage(), null, null, false, false);
        } catch (Exception e) {
            return new AccessScanView(false, "Không thể xác thực mã QR", null, null, false, false);
        }
    }

    public ReceptionistPage findReceptionists(
            GymApiPrincipal principal, String query, String status, String shift, int page) {
        return execute(() -> receptionistService.findAll(
                cleanNullable(query), cleanNullable(status), cleanNullable(shift), page, 15));
    }

    public ReceptionistResponse findReceptionist(GymApiPrincipal principal, String id) {
        return execute(() -> receptionistService.findById(parseUuid(id, "Mã lễ tân không hợp lệ")));
    }

    public AccountOperationResponse createReceptionist(GymApiPrincipal principal, ProfileRequest payload) {
        return execute(() -> receptionistService.create(validated(payload)));
    }

    public ReceptionistResponse updateReceptionist(GymApiPrincipal principal, String id, ProfileRequest payload) {
        return execute(() -> receptionistService.update(
                parseUuid(id, "Mã lễ tân không hợp lệ"), validated(payload)));
    }

    public ReceptionistResponse updateReceptionistStatus(GymApiPrincipal principal, String id, boolean active) {
        return execute(() -> receptionistService.updateStatus(
                parseUuid(id, "Mã lễ tân không hợp lệ"), active));
    }

    public AccountOperationResponse resetReceptionistPassword(GymApiPrincipal principal, String id) {
        return execute(() -> receptionistService.resetPassword(parseUuid(id, "Mã lễ tân không hợp lệ")));
    }

    public void changePassword(GymApiPrincipal principal, ChangePasswordRequest payload) {
        runExecute(() -> authService.changePassword(principalUuid(principal), validated(payload)));
    }

    // ─── Mapping & Execution Helpers ────────────────────────────────────────

    private <T> T execute(Supplier<T> action) {
        try {
            return action.get();
        } catch (MemberClientException ex) {
            throw ex;
        } catch (ResourceNotFoundException | DuplicateResourceException
                | AuthenticationFailedException | IllegalArgumentException
                | IllegalStateException ex) {
            String message = ex.getMessage();
            throw new MemberClientException(
                    (message == null || message.isBlank()) ? "Không thể xử lý yêu cầu." : message, ex);
        } catch (RuntimeException ex) {
            throw new MemberClientException("Không thể xử lý yêu cầu.", ex);
        }
    }

    private void runExecute(Runnable action) {
        execute(() -> {
            action.run();
            return null;
        });
    }

    private <T> T validated(T requestDto) {
        Set<ConstraintViolation<T>> violations = validator.validate(requestDto);
        if (!violations.isEmpty()) {
            String msg = violations.iterator().next().getMessage();
            throw new MemberClientException(
                    (msg == null || msg.isBlank()) ? "Dữ liệu đầu vào không hợp lệ." : msg, null);
        }
        return requestDto;
    }

    private UUID principalUuid(GymApiPrincipal principal) {
        if (principal == null || principal.id() == null || principal.id().isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(principal.id().trim());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private UUID parseUuid(String raw, String errorMessage) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(errorMessage);
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(errorMessage, ex);
        }
    }

    private LocalDate parseOptionalDate(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return LocalDate.parse(raw.trim());
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw, String errorMessage) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(errorMessage, ex);
        }
    }

    private String cleanNullable(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private MemberView toMemberView(MemberResponse m) {
        return new MemberView(
                m.id().toString(),
                m.accountId().toString(),
                m.fullName(),
                m.phone(),
                m.email(),
                m.birthDate(),
                m.gender() == null ? null : m.gender().name(),
                m.citizenId(),
                m.address(),
                m.avatarUrl(),
                m.notes(),
                m.role() == null ? null : m.role().name(),
                m.accountStatus() == null ? null : m.accountStatus().name(),
                m.currentPackageName(),
                m.currentPackageStatus(),
                m.membershipStatus() == null ? null : m.membershipStatus().name(),
                m.membershipEndDate(),
                m.mustChangePassword(),
                m.createdAt(),
                m.updatedAt());
    }

    private SubscriptionView toSubscriptionView(MemberSubscriptionResponse s) {
        return new SubscriptionView(
                s.id().toString(),
                s.packageName(),
                s.durationDays(),
                s.startDate(),
                s.endDate(),
                s.remainingPtSessions(),
                s.frozenDaysTotal(),
                s.status() == null ? null : s.status().name(),
                s.purchasedAt());
    }

    private PackageView toPackageView(MembershipPackageResponse p) {
        return new PackageView(
                p.id().toString(),
                p.packageCode(),
                p.name(),
                p.description(),
                p.durationDays(),
                p.price(),
                p.ptSessionsIncluded(),
                p.status() == null ? null : p.status().name(),
                p.createdAt());
    }

    private TrainerView toTrainerView(TrainerResponse t) {
        return new TrainerView(
                t.id().toString(),
                t.fullName(),
                t.phone(),
                t.email(),
                t.employeeCode(),
                t.hireDate(),
                t.specialization(),
                t.experienceYears(),
                t.certificate(),
                t.biography(),
                t.avatarUrl(),
                t.averageRating(),
                t.reviewCount(),
                t.active());
    }

    private ScheduleView toScheduleView(ScheduleResponse res) {
        return new ScheduleView(
                res.weekStart(),
                res.weekEnd(),
                res.days(),
                res.columns().stream()
                        .map(col -> new DayColumn(
                                col.date(),
                                col.dayLabel(),
                                col.dateLabel(),
                                col.isToday(),
                                col.trainerRows().stream()
                                        .map(row -> new TrainerRow(
                                                row.trainerId(),
                                                row.trainerName(),
                                                row.trainerAvatarUrl(),
                                                row.slots().stream()
                                                        .map(s -> new SlotEntry(
                                                                s.bookingId(),
                                                                s.memberId(),
                                                                s.memberName(),
                                                                s.memberPhone(),
                                                                s.memberAvatarUrl(),
                                                                s.trainerName(),
                                                                s.startTime(),
                                                                s.endTime(),
                                                                s.status(),
                                                                s.statusLabel(),
                                                                s.statusCss()))
                                                        .toList()))
                                        .toList()))
                        .toList(),
                res.totalBookings(),
                res.totalConfirmed(),
                res.totalPending(),
                res.totalCompleted());
    }

    private OperationalStatsView toOperationalStatsView(OperationalStatsResponse s) {
        return new OperationalStatsView(
                s.currentlyInGym(),
                s.todayCheckIns(),
                s.todayCheckOuts(),
                s.capacityLimit(),
                s.occupancyPercent(),
                s.occupancyStatus(),
                s.occupancyStatusCss(),
                s.peakHourRange(),
                s.peakHourCount());
    }

    private LiveCheckInView toLiveCheckInView(LiveCheckInItem item) {
        return new LiveCheckInView(
                item.id().toString(),
                item.memberId().toString(),
                item.personRole(),
                item.memberCode(),
                item.memberName(),
                item.memberPhone(),
                item.memberAvatarUrl(),
                item.packageName(),
                item.gate(),
                item.area(),
                item.checkInTime(),
                item.checkOutTime(),
                item.durationText(),
                item.method() == null ? null : item.method().name(),
                item.isInside(),
                item.statusLabel(),
                item.statusCss(),
                item.manualReason(),
                item.performedByName());
    }

    private TrainerReviewView toTrainerReviewView(TrainerReviewItem r) {
        return new TrainerReviewView(
                r.id(),
                r.trainerId(),
                r.trainerName(),
                r.trainerAvatarUrl(),
                r.memberName(),
                r.memberPhone(),
                r.ratingStars(),
                r.comment(),
                r.createdAt());
    }

    // ─── View & Payload Records ─────────────────────────────────────────────

    public record MemberPage(
            List<MemberView> content,
            int number,
            int totalPages,
            long totalElements,
            boolean first,
            boolean last) {
    }

    public record MemberView(
            String id,
            String accountId,
            String fullName,
            String phone,
            String email,
            LocalDate birthDate,
            String gender,
            String citizenId,
            String address,
            String avatarUrl,
            String notes,
            String role,
            String accountStatus,
            String currentPackageName,
            String currentPackageStatus,
            String membershipStatus,
            LocalDate membershipEndDate,
            boolean mustChangePassword,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record MemberPayload(
            String fullName,
            String phone,
            String email,
            LocalDate birthDate,
            String gender,
            String citizenId,
            String address,
            String avatarUrl,
            String notes) {
    }

    public record SubscriptionView(
            String id,
            String packageName,
            int durationDays,
            LocalDate startDate,
            LocalDate endDate,
            int remainingPtSessions,
            int frozenDaysTotal,
            String status,
            Instant purchasedAt) {
    }

    public record CheckInView(
            String id,
            Instant checkInTime,
            Instant checkOutTime,
            String method,
            String manualReason,
            String packageName) {
    }

    public record MeasurementView(
            String id,
            Instant measuredAt,
            BigDecimal weightKg,
            BigDecimal bodyFatPercent,
            BigDecimal muscleMassKg,
            BigDecimal bodyWaterPercent,
            BigDecimal proteinPercent,
            String note,
            String trainerName) {
    }

    public record PackageView(
            String id,
            String packageCode,
            String name,
            String description,
            int durationDays,
            BigDecimal price,
            int ptSessionsIncluded,
            String status,
            Instant createdAt) {
    }

    public record TrainerOptionView(
            String id,
            String fullName,
            String employeeCode,
            boolean active) {
    }

    public record TrainerView(
            String id,
            String fullName,
            String phone,
            String email,
            String employeeCode,
            LocalDate hireDate,
            String specialization,
            int experienceYears,
            String certificate,
            String biography,
            String avatarUrl,
            double averageRating,
            long reviewCount,
            boolean active) {
    }

    public record TrainerPayload(
            String fullName,
            String phone,
            String email,
            String employeeCode,
            LocalDate hireDate,
            String specialization,
            int experienceYears,
            String certificate,
            String biography,
            String avatarUrl) {
    }

    public record PackagePayload(
            String packageCode,
            String name,
            String description,
            Integer durationDays,
            BigDecimal price,
            Integer ptSessionsIncluded) {
    }

    public record PackageStatusPayload(String status) {
    }

    public record CreateSubscriptionPayload(
            String packageId,
            LocalDate startDate) {
    }

    public record SlotEntry(
            String bookingId,
            String memberId,
            String memberName,
            String memberPhone,
            String memberAvatarUrl,
            String trainerName,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            String statusLabel,
            String statusCss) {
    }

    public record TrainerRow(
            String trainerId,
            String trainerName,
            String trainerAvatarUrl,
            List<SlotEntry> slots) {
    }

    public record DayColumn(
            LocalDate date,
            String dayLabel,
            String dateLabel,
            boolean isToday,
            List<TrainerRow> trainerRows) {
    }

    public record ScheduleView(
            LocalDate weekStart,
            LocalDate weekEnd,
            List<LocalDate> days,
            List<DayColumn> columns,
            int totalBookings,
            int totalConfirmed,
            int totalPending,
            int totalCompleted) {
    }

    public record ScheduleDetailView(
            String bookingId,
            String bookingCode,
            String memberId,
            String memberName,
            String memberCode,
            String memberPhone,
            String memberAvatarUrl,
            String trainerId,
            String trainerName,
            String trainerCode,
            String trainerPhone,
            String trainerAvatarUrl,
            LocalDate trainingDate,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            String statusLabel,
            String statusCss,
            LocalDateTime bookedAt,
            LocalDateTime confirmedAt,
            LocalDateTime cancelledAt,
            String cancelReason,
            boolean rejectedInsteadOfCancelled) {
    }

    public record OperationalStatsView(
            long currentlyInGym,
            long todayCheckIns,
            long todayCheckOuts,
            int capacityLimit,
            int occupancyPercent,
            String occupancyStatus,
            String occupancyStatusCss,
            String peakHourRange,
            long peakHourCount) {
    }

    public record GateTrafficView(
            String gateName,
            String areaName,
            long currentInside,
            long todayTotal,
            int percentage) {
    }

    public record HourlyTrafficView(
            String timeSlot,
            long checkIns,
            long checkOuts) {
    }

    public record LiveCheckInView(
            String id,
            String memberId,
            String personRole,
            String memberCode,
            String memberName,
            String memberPhone,
            String memberAvatarUrl,
            String packageName,
            String gate,
            String area,
            Instant checkInTime,
            Instant checkOutTime,
            String durationText,
            String method,
            boolean isInside,
            String statusLabel,
            String statusCss,
            String manualReason,
            String performedByName) {
    }

    public record AccessScanPayload(String token, String gate) {
    }

    public record AccessScanView(
            boolean success,
            String message,
            String personName,
            String personRole,
            boolean isCheckOut,
            boolean accessGranted) {
    }

    public record OperationsDashboardView(
            LocalDate date,
            OperationalStatsView stats,
            List<GateTrafficView> gateTraffic,
            List<HourlyTrafficView> hourlyTraffic,
            List<LiveCheckInView> logs,
            Instant timestamp) {
    }

    public record TrainingSessionHistoryView(
            String bookingId,
            Instant scheduledStartAt,
            Instant scheduledEndAt,
            String memberId,
            String memberName,
            String memberPhone,
            String memberAvatarUrl,
            String trainerId,
            String trainerName,
            String trainerAvatarUrl,
            String packageName,
            int remainingPtSessions,
            String status,
            String statusLabel,
            String statusCss,
            Instant confirmedAt,
            Instant completedAt,
            String note) {
    }

    public record TrainingHistoryStatsView(
            long total,
            long confirmed,
            long completed,
            long cancelledOrRejected) {
    }

    public record TrainingHistoryView(
            List<TrainingSessionHistoryView> sessions,
            TrainingHistoryStatsView stats) {
    }

    public record DailyTrainingFrequencyView(LocalDate date, String label, long checkIns) {}

    public record HourlyTrainingFrequencyView(String timeSlot, long checkIns, int percentage) {}

    public record MonthlyTrainingReportView(
            LocalDate monthStart,
            long totalCheckIns,
            long activeMembers,
            double averageVisitsPerMember,
            String peakHourRange,
            long peakHourCheckIns,
            List<DailyTrainingFrequencyView> dailyFrequency,
            List<HourlyTrainingFrequencyView> hourlyFrequency) {}

    public record DailyRevenueView(
            LocalDate date,
            String label,
            BigDecimal revenue,
            long transactionCount,
            int percentage) {}

    public record PackageRevenueView(
            String packageId,
            String packageName,
            BigDecimal revenue,
            long transactionCount,
            int percentage) {}

    public record RevenueReportView(
            LocalDate fromDate,
            LocalDate toDate,
            BigDecimal totalRevenue,
            long totalTransactions,
            BigDecimal averageTransaction,
            String bestSellingPackage,
            BigDecimal bestSellingPackageRevenue,
            List<DailyRevenueView> dailyRevenue,
            List<PackageRevenueView> packageRevenue) {}

    public record TrainerReviewView(String id, String trainerId, String trainerName, String trainerAvatarUrl,
            String memberName, String memberPhone, int ratingStars, String comment, Instant createdAt) {}
    public record TrainerReviewStatsView(long totalReviews, double averageRating, long fiveStarReviews,
            long reviewsWithComment) {}
    public record TrainerReviewListView(List<TrainerReviewView> reviews, TrainerReviewStatsView stats) {}

    public record ManualCheckInPayload(
            String memberIdentifier,
            String gate,
            String area,
            String manualReason) {
    }
}
