package com.gymmanagement.api.booking.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.booking.dto.BookingDtos.BookingResponse;
import com.gymmanagement.api.booking.dto.BookingDtos.ReviewRequest;
import com.gymmanagement.api.booking.entity.AvailabilityStatus;
import com.gymmanagement.api.booking.entity.Booking;
import com.gymmanagement.api.booking.entity.BookingStatus;
import com.gymmanagement.api.booking.entity.PTAvailability;
import com.gymmanagement.api.booking.entity.Review;
import com.gymmanagement.api.booking.repository.BookingRepository;
import com.gymmanagement.api.booking.repository.PTAvailabilityRepository;
import com.gymmanagement.api.booking.repository.ReviewRepository;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.notification.service.NotificationService;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import com.gymmanagement.api.trainer.entity.Trainer;
import com.gymmanagement.api.trainer.service.TrainerService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter
            .ofPattern("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN"));
    private static final Set<BookingStatus> ACTIVE = Set.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final BookingRepository bookingRepository;
    private final PTAvailabilityRepository availabilityRepository;
    private final ReviewRepository reviewRepository;
    private final MemberRepository memberRepository;
    private final MemberSubscriptionRepository subscriptionRepository;
    private final AppUserRepository userRepository;
    private final TrainerService trainerService;
    private final NotificationService notificationService;

    public BookingService(BookingRepository bookingRepository,
                          PTAvailabilityRepository availabilityRepository,
                          ReviewRepository reviewRepository,
                          MemberRepository memberRepository,
                          MemberSubscriptionRepository subscriptionRepository,
                          AppUserRepository userRepository,
                          TrainerService trainerService,
                          NotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.availabilityRepository = availabilityRepository;
        this.reviewRepository = reviewRepository;
        this.memberRepository = memberRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.userRepository = userRepository;
        this.trainerService = trainerService;
        this.notificationService = notificationService;
    }

    @Transactional
    public BookingResponse create(UUID accountId, UUID availabilityId) {
        return create(accountId, availabilityId, null);
    }

    @Transactional
    public BookingResponse create(UUID accountId, UUID availabilityId, String notes) {
        expirePending();
        Member member = requireMember(accountId);
        if (!member.getAccount().isEnabled() || member.getAccount().isLocked()) {
            throw new IllegalStateException("Tài khoản hội viên đang bị khóa");
        }
        PTAvailability slot = availabilityRepository.findLockedById(availabilityId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khung giờ"));
        if (slot.getStatus() != AvailabilityStatus.AVAILABLE || !slot.getStartAt().isAfter(Instant.now())) {
            throw new IllegalStateException("Khung giờ không còn khả dụng");
        }
        if (bookingRepository.existsByAvailabilityIdAndStatusIn(availabilityId, ACTIVE)) {
            throw new IllegalStateException("Khung giờ đã được người khác giữ trước");
        }
        MemberSubscription subscription = requireActiveSubscription(member);
        long reservedSessions = bookingRepository.countBySubscriptionIdAndStatusIn(subscription.getId(), ACTIVE);
        if (subscription.getRemainingPtSessions() <= reservedSessions) {
            throw new IllegalStateException("Gói tập không còn đủ lượt PT khả dụng");
        }
        Instant endAt = slot.getEndAt();
        if (bookingRepository.existsByMemberIdAndStatusInAndScheduledStartAtLessThanAndScheduledEndAtGreaterThan(
                member.getId(), ACTIVE, endAt, slot.getStartAt())) {
            throw new IllegalStateException("Bạn đã có lịch tập trùng khung giờ này");
        }
        String cleanNotes = (notes != null && !notes.isBlank()) ? notes.trim() : null;
        Booking booking = bookingRepository.save(new Booking(member, slot.getTrainer(), subscription, slot, cleanNotes));
        slot.setStatus(AvailabilityStatus.RESERVED);
        String goalText = cleanNotes != null ? " Mục tiêu: " + cleanNotes + "." : "";
        notificationService.send(slot.getTrainer().getAccount(), "Yêu cầu đặt lịch PT mới",
                member.getFullName() + " muốn đặt buổi tập vào " + formatSlot(slot)
                        + "." + goalText + " Vui lòng xác nhận hoặc từ chối yêu cầu.", booking.getId());
        return toResponse(booking);
    }

    @Transactional
    public List<BookingResponse> findMine(UUID accountId) {
        expirePending();
        var member = memberRepository.findByAccountId(accountId);
        if (member.isEmpty()) return List.of();
        return toResponses(bookingRepository.findByMemberIdOrderByScheduledStartAtDesc(member.get().getId()), false);
    }

    @Transactional
    public List<BookingResponse> findTrainerBookings(UUID accountId, BookingStatus status) {
        expirePending();
        Trainer trainer = trainerService.requireTrainerByAccount(accountId);
        List<Booking> bookings = status == null
                ? bookingRepository.findByTrainerIdOrderByScheduledStartAtDesc(trainer.getId())
                : bookingRepository.findByTrainerIdAndStatusOrderByScheduledStartAtAsc(trainer.getId(), status);
        return toResponses(bookings, true);
    }

    @Transactional
    public BookingResponse confirm(UUID accountId, UUID bookingId) {
        Booking booking = requireTrainerBooking(accountId, bookingId);
        if (booking.getStatus() != BookingStatus.PENDING) throw new IllegalStateException("Yêu cầu không còn chờ xử lý");
        if (!booking.getScheduledStartAt().isAfter(Instant.now())) throw new IllegalStateException("Yêu cầu đã hết hạn");
        MemberSubscription subscription = booking.getSubscription();
        validateSubscription(subscription);
        booking.confirm(Instant.now());
        notificationService.send(booking.getMember().getAccount(), "Lịch PT đã được xác nhận",
                booking.getTrainer().getAccount().getDisplayName() + " đã xác nhận buổi tập "
                        + formatSlot(booking.getAvailability()) + ".",
                booking.getId());
        return toTrainerResponse(booking);
    }

    @Transactional
    public BookingResponse reject(UUID accountId, UUID bookingId, String reason) {
        Booking booking = requireTrainerBooking(accountId, bookingId);
        booking.reject(requireReason(reason), Instant.now());
        booking.getAvailability().setStatus(AvailabilityStatus.AVAILABLE);
        notificationService.send(booking.getMember().getAccount(), "Yêu cầu đặt lịch bị từ chối",
                "Buổi tập " + formatSlot(booking.getAvailability()) + " đã bị từ chối. Lý do: "
                        + reason.trim(), booking.getId());
        return toTrainerResponse(booking);
    }

    @Transactional
    public BookingResponse cancelByMember(UUID accountId, UUID bookingId, String reason) {
        Booking booking = requireMemberBooking(accountId, bookingId);
        booking.cancelByMember(requireUser(accountId), requireReason(reason), Instant.now());
        booking.getAvailability().setStatus(AvailabilityStatus.AVAILABLE);
        notificationService.send(booking.getTrainer().getAccount(), "Hội viên đã hủy lịch",
                booking.getMember().getFullName() + " đã hủy buổi tập "
                        + formatSlot(booking.getAvailability()) + ". Lý do: " + reason.trim(), booking.getId());
        return toResponse(booking);
    }

    @Transactional
    public BookingResponse cancelByTrainer(UUID accountId, UUID bookingId, String reason) {
        Booking booking = requireTrainerBooking(accountId, bookingId);
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("PT chỉ có thể hủy lịch đã xác nhận");
        }
        booking.cancelByTrainer(requireUser(accountId), requireReason(reason), Instant.now());
        booking.getAvailability().setStatus(AvailabilityStatus.BLOCKED);
        notificationService.send(booking.getMember().getAccount(), "PT đã hủy lịch tập",
                "Buổi tập " + formatSlot(booking.getAvailability()) + " đã bị PT hủy. Lý do: "
                        + reason.trim(), booking.getId());
        return toTrainerResponse(booking);
    }

    @Transactional
    public BookingResponse complete(UUID accountId, UUID bookingId) {
        Booking booking = requireTrainerBooking(accountId, bookingId);
        if (Instant.now().isBefore(booking.getScheduledEndAt())) {
            throw new IllegalStateException("Chỉ có thể hoàn thành sau khi buổi tập kết thúc");
        }
        booking.complete(Instant.now());
        notificationService.send(booking.getMember().getAccount(), "Buổi tập PT đã hoàn thành",
                "Đã trừ 1 lượt PT. Bạn còn " + booking.getSubscription().getRemainingPtSessions() + " lượt",
                booking.getId());
        return toTrainerResponse(booking);
    }

    @Transactional
    public BookingResponse createReview(UUID accountId, UUID bookingId, ReviewRequest request) {
        Booking booking = requireMemberBooking(accountId, bookingId);
        if (reviewRepository.findByBookingId(bookingId).isPresent()) {
            throw new IllegalStateException("Bạn đã đánh giá buổi tập này");
        }
        Review review = reviewRepository.save(new Review(booking, request.ratingStars(), cleanComment(request.comment())));
        return BookingResponse.of(booking, review);
    }

    @Transactional
    public int expirePending() {
        Instant now = Instant.now();
        List<Booking> expired = bookingRepository.findByStatusAndScheduledStartAtLessThan(BookingStatus.PENDING, now);
        expired.forEach(booking -> {
            booking.expire(now);
            booking.getAvailability().setStatus(AvailabilityStatus.BLOCKED);
            notificationService.send(booking.getMember().getAccount(), "Yêu cầu đặt lịch đã hết hạn",
                    "Yêu cầu cho buổi tập " + formatSlot(booking.getAvailability())
                            + " không được PT xử lý trước giờ bắt đầu.", booking.getId());
        });
        return expired.size();
    }

    private Booking requireMemberBooking(UUID accountId, UUID bookingId) {
        Booking booking = requireBooking(bookingId);
        if (!booking.getMember().getAccount().getId().equals(accountId)) {
            throw new AccessDeniedException("Lịch không thuộc hội viên hiện tại");
        }
        return booking;
    }

    private Booking requireTrainerBooking(UUID accountId, UUID bookingId) {
        Booking booking = requireBooking(bookingId);
        if (!booking.getTrainer().getAccount().getId().equals(accountId)) {
            throw new AccessDeniedException("Lịch không thuộc huấn luyện viên hiện tại");
        }
        return booking;
    }

    private Booking requireBooking(UUID bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch tập"));
    }

    private Member requireMember(UUID accountId) {
        return memberRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ hội viên"));
    }

    private AppUser requireUser(UUID accountId) {
        return userRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
    }

    private MemberSubscription requireActiveSubscription(Member member) {
        MemberSubscription candidate = subscriptionRepository
                .findFirstByMemberIdAndStatusOrderByEndDateDesc(member.getId(), SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new IllegalStateException("Bạn chưa có gói tập đang hoạt động"));
        // Serialise bookings for the same subscription so two simultaneous
        // requests cannot both consume the final remaining PT session.
        MemberSubscription subscription = subscriptionRepository.findLockedById(candidate.getId())
                .orElseThrow(() -> new IllegalStateException("Gói tập không còn tồn tại"));
        validateSubscription(subscription);
        return subscription;
    }

    private void validateSubscription(MemberSubscription subscription) {
        LocalDate today = LocalDate.now(VIETNAM);
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE
                || today.isBefore(subscription.getStartDate()) || today.isAfter(subscription.getEndDate())) {
            throw new IllegalStateException("Gói tập không còn hiệu lực");
        }
        if (subscription.getRemainingPtSessions() <= 0) {
            throw new IllegalStateException("Gói tập đã hết lượt PT");
        }
    }

    private String requireReason(String reason) {
        if (reason == null || reason.trim().isEmpty()) throw new IllegalArgumentException("Vui lòng nhập lý do");
        return reason.trim();
    }

    private String cleanComment(String comment) {
        return comment == null || comment.trim().isEmpty() ? null : comment.trim();
    }

    private String formatSlot(PTAvailability slot) {
        var start = slot.getStartAt().atZone(VIETNAM);
        var end = slot.getEndAt().atZone(VIETNAM);
        return TIME_FORMAT.format(start) + " - " + TIME_FORMAT.format(end) + ", " + DATE_FORMAT.format(start);
    }

    private BookingResponse toResponse(Booking booking) {
        return BookingResponse.of(booking, reviewRepository.findByBookingId(booking.getId()).orElse(null),
                availableSessions(booking.getSubscription()));
    }

    private BookingResponse toTrainerResponse(Booking booking) {
        return BookingResponse.forTrainer(booking,
                reviewRepository.findByBookingId(booking.getId()).orElse(null));
    }

    private List<BookingResponse> toResponses(List<Booking> bookings, boolean trainerView) {
        if (bookings.isEmpty()) return List.of();
        Map<UUID, Review> reviewsByBooking = reviewRepository
                .findByBookingIdIn(bookings.stream().map(Booking::getId).toList()).stream()
                .collect(Collectors.toMap(review -> review.getBooking().getId(), Function.identity()));
        Map<UUID, Long> reservedBySubscription = trainerView ? Map.of()
                : bookingRepository.countBySubscriptionIdsAndStatuses(
                                bookings.stream().map(booking -> booking.getSubscription().getId())
                                        .collect(Collectors.toSet()), ACTIVE)
                        .stream()
                        .collect(Collectors.toMap(
                                row -> (UUID) row[0], row -> (Long) row[1]));
        return bookings.stream().map(booking -> trainerView
                ? BookingResponse.forTrainer(booking, reviewsByBooking.get(booking.getId()))
                : BookingResponse.of(booking, reviewsByBooking.get(booking.getId()),
                        Math.max(0, booking.getSubscription().getRemainingPtSessions()
                                - Math.toIntExact(reservedBySubscription.getOrDefault(
                                        booking.getSubscription().getId(), 0L))))).toList();
    }

    private int availableSessions(MemberSubscription subscription) {
        long reserved = bookingRepository.countBySubscriptionIdAndStatusIn(subscription.getId(), ACTIVE);
        return Math.max(0, subscription.getRemainingPtSessions() - Math.toIntExact(reserved));
    }
}
