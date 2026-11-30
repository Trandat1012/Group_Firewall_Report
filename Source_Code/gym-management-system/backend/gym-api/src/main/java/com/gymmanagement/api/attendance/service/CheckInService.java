package com.gymmanagement.api.attendance.service;

import com.gymmanagement.api.attendance.dto.CheckInRecordResponse;
import com.gymmanagement.api.attendance.dto.OperationsDtos.GateTrafficItem;
import com.gymmanagement.api.attendance.dto.OperationsDtos.HourlyTrafficItem;
import com.gymmanagement.api.attendance.dto.OperationsDtos.LiveCheckInItem;
import com.gymmanagement.api.attendance.dto.OperationsDtos.ManualCheckInRequest;
import com.gymmanagement.api.attendance.dto.OperationsDtos.OperationalStatsResponse;
import com.gymmanagement.api.attendance.dto.OperationsDtos.OperationsDashboardResponse;
import com.gymmanagement.api.attendance.entity.CheckInMethod;
import com.gymmanagement.api.attendance.entity.CheckInRecord;
import com.gymmanagement.api.attendance.entity.TrainerCheckInRecord;
import com.gymmanagement.api.attendance.repository.CheckInRecordRepository;
import com.gymmanagement.api.attendance.repository.TrainerCheckInRecordRepository;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import com.gymmanagement.api.staff.entity.Receptionist;
import com.gymmanagement.api.staff.repository.ReceptionistRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckInService {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int DEFAULT_CAPACITY_LIMIT = 150;

    private static final List<String[]> STANDARD_GATES = List.of(
            new String[]{"Quầy lễ tân", "Khu vực lễ tân"},
            new String[]{"Cổng chính (Turnstile A)", "Tầng 1 - Khu Cardio & Máy tập"},
            new String[]{"Cổng phụ (Turnstile B)", "Tầng 1 - Khu Free Weights (Tạ tự do)"},
            new String[]{"Cửa Zone C", "Tầng 2 - Phòng tập Yoga & Group-X"},
            new String[]{"Cửa VIP / PT Zone", "Tầng 2 - Khu huấn luyện cá nhân PT"},
            new String[]{"Cửa Bể bơi & Sauna", "Tầng 3 - Bể bơi & Thư giãn"}
    );

    private final CheckInRecordRepository checkInRecordRepository;
    private final MemberRepository memberRepository;
    private final MemberSubscriptionRepository subscriptionRepository;
    private final ReceptionistRepository receptionistRepository;
    private final TrainerCheckInRecordRepository trainerCheckInRecordRepository;

    public CheckInService(
            CheckInRecordRepository checkInRecordRepository,
            MemberRepository memberRepository,
            MemberSubscriptionRepository subscriptionRepository,
            ReceptionistRepository receptionistRepository,
            TrainerCheckInRecordRepository trainerCheckInRecordRepository) {
        this.checkInRecordRepository = checkInRecordRepository;
        this.memberRepository = memberRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.receptionistRepository = receptionistRepository;
        this.trainerCheckInRecordRepository = trainerCheckInRecordRepository;
    }

    @Transactional(readOnly = true)
    public List<CheckInRecordResponse> findByMember(UUID memberId) {
        return checkInRecordRepository
                .findByMemberIdOrderByCheckInTimeDesc(memberId)
                .stream()
                .map(CheckInRecordResponse::from)
                .toList();
    }

    /**
     * Lightweight summary stats using SQL COUNT queries for Home Dashboard.
     */
    @Transactional(readOnly = true)
    public OperationalStatsResponse getTodaySummaryStats(LocalDate date) {
        LocalDate targetDate = (date != null) ? date : LocalDate.now(VIETNAM);
        Instant dayStart = targetDate.atStartOfDay(VIETNAM).toInstant();
        Instant dayEnd = targetDate.plusDays(1).atStartOfDay(VIETNAM).toInstant();

        long memberTotal = checkInRecordRepository.countByCheckInTimeBetween(dayStart, dayEnd);
        long trainerTotal = trainerCheckInRecordRepository.countByCheckInTimeBetween(dayStart, dayEnd);
        long todayCheckIns = memberTotal + trainerTotal;

        long memberInside = checkInRecordRepository.countByCheckInTimeBetweenAndCheckOutTimeIsNull(dayStart, dayEnd);
        long trainerInside = trainerCheckInRecordRepository.countByCheckInTimeBetweenAndCheckOutTimeIsNull(dayStart, dayEnd);
        long currentlyInGym = memberInside + trainerInside;
        long todayCheckOuts = Math.max(0, todayCheckIns - currentlyInGym);

        int occupancyPercent = (int) Math.min(100, Math.round((double) currentlyInGym * 100 / DEFAULT_CAPACITY_LIMIT));
        String occupancyStatus = occupancyPercent < 45 ? "Thông thoáng"
                : (occupancyPercent < 75 ? "Bình thường" : (occupancyPercent < 90 ? "Đông đúc" : "Quá tải"));
        String occupancyStatusCss = occupancyPercent < 75 ? "status-active"
                : (occupancyPercent < 90 ? "status-on-hold" : "status-locked");

        return new OperationalStatsResponse(
                currentlyInGym,
                todayCheckIns,
                todayCheckOuts,
                DEFAULT_CAPACITY_LIMIT,
                occupancyPercent,
                occupancyStatus,
                occupancyStatusCss,
                "17:00 - 19:00",
                0
        );
    }

    /**
     * Get full real-time operational dashboard for Admin.
     */
    @Transactional(readOnly = true)
    public OperationsDashboardResponse getOperationsDashboard(
            LocalDate date,
            String gateFilter,
            String statusFilter,
            String query) {

        LocalDate targetDate = (date != null) ? date : LocalDate.now(VIETNAM);
        Instant dayStart = targetDate.atStartOfDay(VIETNAM).toInstant();
        Instant dayEnd = targetDate.plusDays(1).atStartOfDay(VIETNAM).toInstant();

        List<CheckInRecord> records = checkInRecordRepository
                .findByCheckInTimeBetweenOrderByCheckInTimeDesc(dayStart, dayEnd);
        List<TrainerCheckInRecord> trainerRecords = trainerCheckInRecordRepository
                .findByCheckInTimeBetweenOrderByCheckInTimeDesc(dayStart, dayEnd);

        Instant now = Instant.now();
        List<LiveCheckInItem> allLogs = new ArrayList<>();
        records.stream().map(record -> toLiveItem(record, now)).forEach(allLogs::add);
        trainerRecords.stream().map(record -> toLiveItem(record, now)).forEach(allLogs::add);
        allLogs.sort(Comparator.comparing(LiveCheckInItem::checkInTime).reversed());

        // 1. Calculate overall operational metrics
        long currentlyInGym = allLogs.stream().filter(LiveCheckInItem::isInside).count();
        long todayCheckIns = allLogs.size();
        long todayCheckOuts = allLogs.stream().filter(item -> item.checkOutTime() != null).count();

        int occupancyPercent = (int) Math.min(100, Math.round((double) currentlyInGym * 100 / DEFAULT_CAPACITY_LIMIT));
        String occupancyStatus;
        String occupancyStatusCss;
        if (occupancyPercent < 45) {
            occupancyStatus = "Thông thoáng";
            occupancyStatusCss = "status-active";
        } else if (occupancyPercent < 75) {
            occupancyStatus = "Bình thường";
            occupancyStatusCss = "status-active";
        } else if (occupancyPercent < 90) {
            occupancyStatus = "Đông đúc";
            occupancyStatusCss = "status-on-hold";
        } else {
            occupancyStatus = "Quá tải";
            occupancyStatusCss = "status-locked";
        }

        // 2. Calculate hourly distribution & peak hour
        List<HourlyTrafficItem> hourlyTraffic = calculateHourlyTraffic(allLogs);
        String peakHourRange = "17:00 - 19:00";
        long peakHourCount = 0;
        for (HourlyTrafficItem h : hourlyTraffic) {
            if (h.checkIns() > peakHourCount) {
                peakHourCount = h.checkIns();
                peakHourRange = h.timeSlot();
            }
        }

        OperationalStatsResponse stats = new OperationalStatsResponse(
                currentlyInGym,
                todayCheckIns,
                todayCheckOuts,
                DEFAULT_CAPACITY_LIMIT,
                occupancyPercent,
                occupancyStatus,
                occupancyStatusCss,
                peakHourRange,
                peakHourCount
        );

        // 3. Calculate Gate & Area Traffic
        List<GateTrafficItem> gateTraffic = calculateGateTraffic(allLogs, currentlyInGym);

        // 4. Filter records for live table view
        String keyword = (query != null) ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<LiveCheckInItem> liveLogs = allLogs.stream()
                .filter(item -> {
                    if (gateFilter != null && !gateFilter.isBlank() && !gateFilter.equalsIgnoreCase("ALL")) {
                        if (!item.gate().equalsIgnoreCase(gateFilter.trim())) {
                            return false;
                        }
                    }
                    if (statusFilter != null && !statusFilter.isBlank()) {
                        if ("IN_GYM".equalsIgnoreCase(statusFilter) && !item.isInside()) {
                            return false;
                        }
                        if ("CHECKED_OUT".equalsIgnoreCase(statusFilter) && item.isInside()) {
                            return false;
                        }
                    }
                    if (!keyword.isEmpty()) {
                        boolean matchName = item.memberName() != null
                                && item.memberName().toLowerCase(Locale.ROOT).contains(keyword);
                        boolean matchPhone = item.memberPhone() != null && item.memberPhone().contains(keyword);
                        boolean matchCode = item.memberCode() != null
                                && item.memberCode().toLowerCase(Locale.ROOT).contains(keyword);
                        return matchName || matchPhone || matchCode;
                    }
                    return true;
                })
                .toList();

        return new OperationsDashboardResponse(targetDate, stats, gateTraffic, hourlyTraffic, liveLogs, now);
    }

    /**
     * Perform quick manual check-in by Admin / Staff.
     */
    @Transactional
    public LiveCheckInItem manualCheckIn(ManualCheckInRequest request, UUID performedByAccountId) {
        String identifier = request.memberIdentifier().trim();
        Member member = memberRepository.findByPhone(identifier)
                .or(() -> memberRepository.findByMemberCode(identifier))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội viên với SĐT hoặc Mã: " + identifier));

        if (!member.getAccount().isEnabled() || member.getAccount().isLocked()) {
            throw new IllegalStateException("Tài khoản hội viên đang ở trạng thái ngừng hoạt động hoặc bị khóa");
        }

        // Check active subscription
        MemberSubscription subscription = subscriptionRepository
                .findFirstByMemberIdAndStatusOrderByEndDateDesc(member.getId(), SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new IllegalStateException("Hội viên chưa có gói tập nào đang hoạt động"));

        LocalDate today = LocalDate.now(VIETNAM);
        if (today.isBefore(subscription.getStartDate()) || today.isAfter(subscription.getEndDate())) {
            throw new IllegalStateException("Gói tập của hội viên chưa bắt đầu hoặc đã hết hạn");
        }

        // Prevent double active check-in
        List<CheckInRecord> activeCheckIns = checkInRecordRepository
                .findByMemberIdAndCheckOutTimeIsNullOrderByCheckInTimeDesc(member.getId());
        if (!activeCheckIns.isEmpty()) {
            throw new IllegalStateException("Hội viên hiện đang ở trong phòng tập (chưa check-out lượt trước lúc "
                    + formatTime(activeCheckIns.get(0).getCheckInTime()) + ")");
        }

        Receptionist receptionist = null;
        if (performedByAccountId != null) {
            receptionist = receptionistRepository.findByAccountId(performedByAccountId).orElse(null);
        }

        String gate = (request.gate() != null && !request.gate().isBlank()) ? request.gate().trim() : "Cổng chính (Turnstile A)";
        String area = (request.area() != null && !request.area().isBlank()) ? request.area().trim() : "Tầng 1 - Khu Cardio & Máy tập";
        String reason = (request.manualReason() != null && !request.manualReason().isBlank()) ? request.manualReason().trim() : "Admin / Lễ tân check-in thủ công tại quầy";

        Instant now = Instant.now();
        CheckInRecord newRecord = new CheckInRecord(
                member,
                subscription,
                receptionist,
                reason,
                gate,
                area,
                now
        );

        CheckInRecord saved = checkInRecordRepository.save(newRecord);
        return toLiveItem(saved, now);
    }

    // ─── Calculation Helpers ────────────────────────────────────────────────

    private List<GateTrafficItem> calculateGateTraffic(List<LiveCheckInItem> records, long totalInside) {
        Map<String, long[]> gateMap = new LinkedHashMap<>();
        for (String[] g : STANDARD_GATES) {
            gateMap.put(g[0], new long[]{0, 0}); // [currentInside, todayTotal]
        }

        for (LiveCheckInItem item : records) {
            String gate = item.gate();
            long[] counts = gateMap.computeIfAbsent(gate, k -> new long[]{0, 0});
            counts[1]++; // today total
            if (item.isInside()) {
                counts[0]++; // current inside
            }
        }

        List<GateTrafficItem> result = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : gateMap.entrySet()) {
            String gateName = entry.getKey();
            long inside = entry.getValue()[0];
            long total = entry.getValue()[1];
            int percentage = totalInside > 0 ? (int) Math.round((double) inside * 100 / totalInside) : 0;

            String areaName = "Khu vực tập luyện";
            for (String[] g : STANDARD_GATES) {
                if (g[0].equalsIgnoreCase(gateName)) {
                    areaName = g[1];
                    break;
                }
            }

            result.add(new GateTrafficItem(gateName, areaName, inside, total, percentage));
        }

        return result;
    }

    private List<HourlyTrafficItem> calculateHourlyTraffic(List<LiveCheckInItem> records) {
        String[] slots = {
                "06:00 - 08:00",
                "08:00 - 10:00",
                "10:00 - 12:00",
                "12:00 - 14:00",
                "14:00 - 16:00",
                "16:00 - 18:00",
                "18:00 - 20:00",
                "20:00 - 22:00"
        };

        int[][] hourRanges = {
                {6, 8}, {8, 10}, {10, 12}, {12, 14}, {14, 16}, {16, 18}, {18, 20}, {20, 22}
        };

        Map<String, long[]> counts = new LinkedHashMap<>();
        for (String slot : slots) {
            counts.put(slot, new long[]{0, 0}); // [ins, outs]
        }

        for (LiveCheckInItem item : records) {
            int inHour = item.checkInTime().atZone(VIETNAM).getHour();
            for (int i = 0; i < hourRanges.length; i++) {
                if (inHour >= hourRanges[i][0] && inHour < hourRanges[i][1]) {
                    counts.get(slots[i])[0]++;
                    break;
                }
            }

            if (item.checkOutTime() != null) {
                int outHour = item.checkOutTime().atZone(VIETNAM).getHour();
                for (int i = 0; i < hourRanges.length; i++) {
                    if (outHour >= hourRanges[i][0] && outHour < hourRanges[i][1]) {
                        counts.get(slots[i])[1]++;
                        break;
                    }
                }
            }
        }

        List<HourlyTrafficItem> result = new ArrayList<>();
        for (String slot : slots) {
            long[] val = counts.get(slot);
            result.add(new HourlyTrafficItem(slot, val[0], val[1]));
        }
        return result;
    }

    private LiveCheckInItem toLiveItem(CheckInRecord r, Instant now) {
        Member m = r.getMember();
        boolean isInside = (r.getCheckOutTime() == null);
        String durationText = formatDuration(r.getCheckInTime(), r.getCheckOutTime(), now);
        String statusLabel = isInside ? "Đang tập" : "Đã ra về";
        String statusCss = isInside ? "status-active" : "status-inactive";

        String packageName = (r.getSubscription() != null && r.getSubscription().getMembershipPackage() != null)
                ? r.getSubscription().getMembershipPackage().getName()
                : "Gói tập hội viên";

        String performedByName = (r.getPerformedBy() != null && r.getPerformedBy().getAccount() != null)
                ? r.getPerformedBy().getAccount().getDisplayName()
                : (r.getMethod() == CheckInMethod.QR ? "Tự quét QR" : "Hệ thống");

        return new LiveCheckInItem(
                r.getId(),
                m.getId(),
                "MEMBER",
                m.getMemberCode(),
                m.getFullName(),
                m.getPhone(),
                m.getAvatarUrl(),
                packageName,
                r.getGate(),
                r.getArea(),
                r.getCheckInTime(),
                r.getCheckOutTime(),
                durationText,
                r.getMethod(),
                isInside,
                statusLabel,
                statusCss,
                r.getManualReason(),
                performedByName
        );
    }

    private LiveCheckInItem toLiveItem(TrainerCheckInRecord record, Instant now) {
        var trainer = record.getTrainer();
        var account = trainer.getAccount();
        boolean isInside = record.getCheckOutTime() == null;
        return new LiveCheckInItem(
                record.getId(),
                trainer.getId(),
                "TRAINER",
                trainer.getEmployeeCode(),
                account.getDisplayName(),
                account.getPhone(),
                trainer.getAvatarUrl(),
                "Huấn luyện viên",
                record.getGate(),
                "Khu vực nhân sự / PT",
                record.getCheckInTime(),
                record.getCheckOutTime(),
                formatDuration(record.getCheckInTime(), record.getCheckOutTime(), now),
                CheckInMethod.QR,
                isInside,
                isInside ? "Đang có mặt" : "Đã ra về",
                isInside ? "status-active" : "status-inactive",
                null,
                "Tự quét QR");
    }

    private String formatDuration(Instant start, Instant end, Instant now) {
        Instant finish = (end != null) ? end : now;
        long minutes = Math.max(0, Duration.between(start, finish).toMinutes());
        if (minutes < 2) {
            return "Vừa vào";
        }
        if (minutes < 60) {
            return minutes + " phút";
        }
        long hours = minutes / 60;
        long remainMin = minutes % 60;
        if (remainMin == 0) {
            return hours + " giờ";
        }
        return hours + "h " + remainMin + "p";
    }

    private String formatTime(Instant instant) {
        return instant.atZone(VIETNAM).toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString();
    }

}
