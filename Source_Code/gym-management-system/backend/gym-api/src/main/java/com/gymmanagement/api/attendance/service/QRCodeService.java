package com.gymmanagement.api.attendance.service;

import com.gymmanagement.api.attendance.entity.CheckInRecord;
import com.gymmanagement.api.attendance.entity.QRCodeStatus;
import com.gymmanagement.api.attendance.entity.QRCodeToken;
import com.gymmanagement.api.attendance.entity.TrainerQRCodeToken;
import com.gymmanagement.api.attendance.entity.TrainerCheckInRecord;
import com.gymmanagement.api.attendance.repository.CheckInRecordRepository;
import com.gymmanagement.api.attendance.repository.QRCodeTokenRepository;
import com.gymmanagement.api.attendance.repository.TrainerQRCodeTokenRepository;
import com.gymmanagement.api.attendance.repository.TrainerCheckInRecordRepository;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import com.gymmanagement.api.trainer.entity.Trainer;
import com.gymmanagement.api.trainer.repository.TrainerRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QRCodeService {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int QR_VALID_SECONDS = 30;

    private final QRCodeTokenRepository qrCodeTokenRepository;
    private final TrainerQRCodeTokenRepository trainerQRCodeTokenRepository;
    private final MemberRepository memberRepository;
    private final MemberSubscriptionRepository subscriptionRepository;
    private final CheckInRecordRepository checkInRecordRepository;
    private final TrainerRepository trainerRepository;
    private final TrainerCheckInRecordRepository trainerCheckInRecordRepository;

    public QRCodeService(
            QRCodeTokenRepository qrCodeTokenRepository,
            TrainerQRCodeTokenRepository trainerQRCodeTokenRepository,
            MemberRepository memberRepository,
            MemberSubscriptionRepository subscriptionRepository,
            CheckInRecordRepository checkInRecordRepository,
            TrainerRepository trainerRepository,
            TrainerCheckInRecordRepository trainerCheckInRecordRepository) {
        this.qrCodeTokenRepository = qrCodeTokenRepository;
        this.trainerQRCodeTokenRepository = trainerQRCodeTokenRepository;
        this.memberRepository = memberRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.checkInRecordRepository = checkInRecordRepository;
        this.trainerRepository = trainerRepository;
        this.trainerCheckInRecordRepository = trainerCheckInRecordRepository;
    }

    @Transactional
    public QRCodeResponse generateQRCode(UUID accountId) {
        Optional<Member> member = memberRepository.findByAccountId(accountId);
        if (member.isPresent()) {
            return generateMemberQRCode(member.get());
        }
        Optional<Trainer> trainer = trainerRepository.findByAccountId(accountId);
        if (trainer.isPresent()) {
            return generateTrainerQRCode(trainer.get());
        }
        throw new ResourceNotFoundException("Không tìm thấy hồ sơ tạo mã ra vào.");
    }

    private QRCodeResponse generateMemberQRCode(Member member) {
        if (!member.getAccount().isEnabled() || member.getAccount().isLocked()) {
            throw new IllegalStateException("Tài khoản hội viên đang bị khóa");
        }
        LocalDate today = LocalDate.now(VIETNAM);
        boolean hasActiveSubscription = subscriptionRepository
                .findByMemberIdOrderByStartDateDesc(member.getId())
                .stream()
                .anyMatch(subscription -> subscription.getStatus() == SubscriptionStatus.ACTIVE
                        && !today.isBefore(subscription.getStartDate())
                        && !today.isAfter(subscription.getEndDate()));
        if (!hasActiveSubscription) {
            throw new IllegalStateException(
                    "Hội viên chưa có gói tập đang hoạt động để tạo mã ra vào");
        }
        List<QRCodeToken> activeTokens = qrCodeTokenRepository
                .findByMemberIdAndStatus(member.getId(), QRCodeStatus.ACTIVE);
        Instant now = Instant.now();
        markTokensUsed(activeTokens, now);
        String tokenHash = newToken();
        Instant expiresAt = now.plusSeconds(QR_VALID_SECONDS);
        qrCodeTokenRepository.save(new QRCodeToken(member, tokenHash, now, expiresAt));
        return new QRCodeResponse(tokenHash, expiresAt.toEpochMilli());
    }

    private QRCodeResponse generateTrainerQRCode(Trainer trainer) {
        if (!trainer.getAccount().isEnabled() || trainer.getAccount().isLocked()) {
            throw new IllegalStateException("Tài khoản huấn luyện viên không được phép ra vào");
        }
        List<TrainerQRCodeToken> activeTokens = trainerQRCodeTokenRepository
                .findByTrainerIdAndStatus(trainer.getId(), QRCodeStatus.ACTIVE);
        Instant now = Instant.now();
        activeTokens.forEach(token -> token.markUsed(now));
        trainerQRCodeTokenRepository.saveAll(activeTokens);
        String tokenHash = newToken();
        Instant expiresAt = now.plusSeconds(QR_VALID_SECONDS);
        trainerQRCodeTokenRepository.save(new TrainerQRCodeToken(trainer, tokenHash, now, expiresAt));
        return new QRCodeResponse(tokenHash, expiresAt.toEpochMilli());
    }

    private void markTokensUsed(List<QRCodeToken> tokens, Instant instant) {
        tokens.forEach(token -> token.markUsed(instant));
        qrCodeTokenRepository.saveAll(tokens);
    }

    private String newToken() {
        return UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
    }

    @Transactional
    public CheckInResult processTurnstileCheckIn(String tokenHash, String gate) {
        Instant now = Instant.now();
        Optional<QRCodeToken> memberToken = qrCodeTokenRepository.findByTokenHash(tokenHash);
        if (memberToken.isPresent()) {
            QRCodeToken token = memberToken.get();
            if (!token.isUsableAt(now)) {
                throw new IllegalStateException("Mã QR đã hết hạn, vui lòng làm mới mã");
            }
            return processMemberAccess(token, gate, now);
        }

        TrainerQRCodeToken token = trainerQRCodeTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ResourceNotFoundException("Mã QR không tồn tại"));
        if (!token.isUsableAt(now)) {
            throw new IllegalStateException("Mã QR đã hết hạn, vui lòng làm mới mã");
        }
        return processTrainerAccess(token, gate, now);
    }

    private CheckInResult processTrainerAccess(TrainerQRCodeToken token, String gate, Instant now) {
        Trainer trainer = token.getTrainer();
        String name = trainer.getAccount().getDisplayName();
        List<TrainerCheckInRecord> activeCheckIns = trainerCheckInRecordRepository
                .findByTrainerIdAndCheckOutTimeIsNullOrderByCheckInTimeDesc(trainer.getId());
        if (!activeCheckIns.isEmpty()) {
            // Close every legacy open row in one scan so the next scan is always
            // a new check-in, even if old data accidentally contains duplicates.
            activeCheckIns.forEach(record -> record.checkOut(now));
            trainerCheckInRecordRepository.saveAll(activeCheckIns);
            token.markUsed(now);
            return new CheckInResult(
                    true, "Check-out huấn luyện viên thành công", name, "TRAINER", true, true);
        }

        if (!trainer.getAccount().isEnabled() || trainer.getAccount().isLocked()) {
            token.markUsed(now);
            return CheckInResult.denied(
                    "Tài khoản huấn luyện viên đang bị khóa hoặc ngừng hoạt động",
                    name,
                    "TRAINER");
        }

        String accessGate = gate == null || gate.isBlank() ? "Quầy lễ tân" : gate;
        trainerCheckInRecordRepository.save(new TrainerCheckInRecord(trainer, token, accessGate, now));
        token.markUsed(now);
        return new CheckInResult(
                true, "Check-in huấn luyện viên thành công", name, "TRAINER", false, true);
    }

    private CheckInResult processMemberAccess(QRCodeToken token, String gate, Instant now) {
        Member member = token.getMember();
        String name = member.getFullName();
        List<CheckInRecord> activeCheckIns = checkInRecordRepository
                .findByMemberIdAndCheckOutTimeIsNullOrderByCheckInTimeDesc(member.getId());
        if (!activeCheckIns.isEmpty()) {
            // Historical/demo data may contain more than one unfinished visit.
            // Finish all of them now to restore the check-in/check-out invariant.
            activeCheckIns.forEach(record -> record.checkOut(now));
            checkInRecordRepository.saveAll(activeCheckIns);
            token.markUsed(now);
            return new CheckInResult(
                    true, "Check-out thành công", name, "MEMBER", true, true);
        }

        if (!member.getAccount().isEnabled() || member.getAccount().isLocked()) {
            token.markUsed(now);
            return CheckInResult.denied("Tài khoản hội viên đang bị khóa", name, "MEMBER");
        }

        List<MemberSubscription> subscriptions = subscriptionRepository
                .findByMemberIdOrderByStartDateDesc(member.getId());
        if (subscriptions.isEmpty()) {
            token.markUsed(now);
            return CheckInResult.denied("Hội viên chưa có gói tập hợp lệ", name, "MEMBER");
        }
        LocalDate today = LocalDate.now(VIETNAM);
        MemberSubscription subscription = subscriptions.stream()
                .filter(item -> item.getStatus() == SubscriptionStatus.ACTIVE
                        || item.getStatus() == SubscriptionStatus.ON_HOLD)
                .filter(item -> !today.isBefore(item.getStartDate()) && !today.isAfter(item.getEndDate()))
                .findFirst()
                .orElse(null);
        if (subscription == null) {
            token.markUsed(now);
            return CheckInResult.denied(
                    "Hội viên chưa có gói tập đang trong thời hạn sử dụng", name, "MEMBER");
        }
        if (subscription.getStatus() == SubscriptionStatus.ON_HOLD) {
            token.markUsed(now);
            return CheckInResult.denied("Gói tập đang được bảo lưu", name, "MEMBER");
        }
        if (subscription.getStatus() == SubscriptionStatus.EXPIRED
                || today.isBefore(subscription.getStartDate())
                || today.isAfter(subscription.getEndDate())) {
            token.markUsed(now);
            return CheckInResult.denied(
                    "Gói tập chưa đến ngày sử dụng hoặc đã hết hạn", name, "MEMBER");
        }

        String accessGate = gate == null || gate.isBlank() ? "Cổng chính" : gate;
        CheckInRecord record = new CheckInRecord(
                member, subscription, token, accessGate, "Khu vực lễ tân", now);
        checkInRecordRepository.save(record);
        token.markUsed(now);
        return new CheckInResult(
                true, "Check-in thành công", name, "MEMBER", false, true);
    }

    public record QRCodeResponse(String qrToken, long expiresAtTime) {}

    public record CheckInResult(
            boolean success,
            String message,
            String personName,
            String personRole,
            boolean isCheckOut,
            boolean accessGranted) {
        public static CheckInResult denied(String message, String personName, String personRole) {
            return new CheckInResult(false, message, personName, personRole, false, false);
        }
    }
}
