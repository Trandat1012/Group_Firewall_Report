package com.gymmanagement.api.trainer.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.auth.service.TemporaryPasswordGenerator;
import com.gymmanagement.api.auth.service.email.EmailService;
import com.gymmanagement.api.booking.entity.AvailabilityStatus;
import com.gymmanagement.api.booking.entity.BookingStatus;
import com.gymmanagement.api.booking.entity.PTAvailability;
import com.gymmanagement.api.booking.repository.BookingRepository;
import com.gymmanagement.api.booking.repository.PTAvailabilityRepository;
import com.gymmanagement.api.booking.repository.ReviewRepository;
import com.gymmanagement.api.shared.cache.AdminLookupCache;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import com.gymmanagement.api.shared.exception.DuplicateResourceException;
import com.gymmanagement.api.trainer.dto.TrainerOption;
import com.gymmanagement.api.trainer.dto.TrainerDtos.AvailabilityResponse;
import com.gymmanagement.api.trainer.dto.TrainerDtos.CreateTrainerRequest;
import com.gymmanagement.api.trainer.dto.TrainerDtos.RecurringAvailabilityRequest;
import com.gymmanagement.api.trainer.dto.TrainerDtos.TrainerResponse;
import com.gymmanagement.api.trainer.dto.TrainerDtos.UpdateTrainerRequest;
import com.gymmanagement.api.trainer.entity.Trainer;
import com.gymmanagement.api.trainer.repository.TrainerRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Locale;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrainerService {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<BookingStatus> ACTIVE_BOOKINGS = Set.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final TrainerRepository trainerRepository;
    private final PTAvailabilityRepository availabilityRepository;
    private final BookingRepository bookingRepository;
    private final ReviewRepository reviewRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final EmailService emailService;
    private final AdminLookupCache lookupCache;

    public TrainerService(TrainerRepository trainerRepository, PTAvailabilityRepository availabilityRepository,
                          BookingRepository bookingRepository, ReviewRepository reviewRepository,
                          AppUserRepository userRepository, PasswordEncoder passwordEncoder,
                          TemporaryPasswordGenerator passwordGenerator, EmailService emailService) {
        this(trainerRepository, availabilityRepository, bookingRepository, reviewRepository,
                userRepository, passwordEncoder, passwordGenerator, emailService, (AdminLookupCache) null);
    }

    @Autowired
    public TrainerService(TrainerRepository trainerRepository, PTAvailabilityRepository availabilityRepository,
                          BookingRepository bookingRepository, ReviewRepository reviewRepository,
                          AppUserRepository userRepository, PasswordEncoder passwordEncoder,
                          TemporaryPasswordGenerator passwordGenerator, EmailService emailService,
                          ObjectProvider<AdminLookupCache> lookupCacheProvider) {
        this(trainerRepository, availabilityRepository, bookingRepository, reviewRepository,
                userRepository, passwordEncoder, passwordGenerator, emailService,
                lookupCacheProvider == null ? null : lookupCacheProvider.getIfAvailable());
    }

    private TrainerService(TrainerRepository trainerRepository, PTAvailabilityRepository availabilityRepository,
                           BookingRepository bookingRepository, ReviewRepository reviewRepository,
                           AppUserRepository userRepository, PasswordEncoder passwordEncoder,
                           TemporaryPasswordGenerator passwordGenerator, EmailService emailService,
                           AdminLookupCache lookupCache) {
        this.trainerRepository = trainerRepository;
        this.availabilityRepository = availabilityRepository;
        this.bookingRepository = bookingRepository;
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.emailService = emailService;
        this.lookupCache = lookupCache;
    }

    @Transactional
    public TrainerResponse create(CreateTrainerRequest request) {
        String phone = request.phone().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String employeeCode = generateEmployeeCode();
        if (userRepository.existsByPhone(phone)) {
            throw new DuplicateResourceException("Số điện thoại đã được sử dụng");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email đã được sử dụng");
        }
        String temporaryPassword = passwordGenerator.generate();
        try {
            AppUser account = new AppUser(phone, email, passwordEncoder.encode(temporaryPassword),
                    UserRole.TRAINER, true);
            account.setDisplayName(request.fullName().trim());
            userRepository.saveAndFlush(account);
            Trainer trainer = new Trainer(account, employeeCode, request.hireDate(),
                    request.specialization().trim(), request.experienceYears(), clean(request.certificate()),
                    clean(request.biography()));
            trainer.setAvatarUrl(clean(request.avatarUrl()));
            trainerRepository.saveAndFlush(trainer);
            if (lookupCache != null) lookupCache.evictTrainerOptions();
            emailService.sendTrainerTemporaryPassword(email, account.getDisplayName(), phone, temporaryPassword);
            return toResponse(trainer);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("Số điện thoại hoặc email đã được sử dụng", exception);
        }
    }

    @Transactional
    public TrainerResponse update(UUID trainerId, UpdateTrainerRequest request) {
        Trainer trainer = requireTrainer(trainerId);
        AppUser account = trainer.getAccount();
        String phone = request.phone().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByPhoneAndIdNot(phone, account.getId())) {
            throw new DuplicateResourceException("Số điện thoại đã được sử dụng");
        }
        if (userRepository.existsByEmailAndIdNot(email, account.getId())) {
            throw new DuplicateResourceException("Email đã được sử dụng");
        }
        try {
            account.setDisplayName(request.fullName().trim());
            account.setPhone(phone);
            account.setEmail(email);
            trainer.setHireDate(request.hireDate());
            trainer.updateProfile(request.specialization().trim(), request.experienceYears(),
                    clean(request.certificate()), clean(request.biography()));
            trainer.setAvatarUrl(clean(request.avatarUrl()));
            userRepository.flush();
            trainerRepository.flush();
            if (lookupCache != null) {
                lookupCache.evictTrainerOptions();
                lookupCache.evictAccount(account.getId());
            }
            return toResponse(trainer);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("Số điện thoại hoặc email đã được sử dụng", exception);
        }
    }

    @Transactional
    public TrainerResponse updateActiveStatus(UUID trainerId, boolean active) {
        Trainer trainer = requireTrainer(trainerId);
        trainer.getAccount().setEnabled(active);
        if (active) trainer.getAccount().setLocked(false);
        if (lookupCache != null) {
            lookupCache.evictTrainerOptions();
            lookupCache.evictAccount(trainer.getAccount().getId());
        }
        return toResponse(trainer);
    }

    @Transactional(readOnly = true)
    public List<TrainerOption> findAllOptions() {
        if (lookupCache == null) {
            return trainerRepository.findAllOptions();
        }
        return lookupCache.getOrLoadTrainerOptions(trainerRepository::findAllOptions);
    }

    @Transactional(readOnly = true)
    public List<TrainerResponse> findAll() {
        List<Trainer> trainers = trainerRepository.findAll();
        if (trainers.isEmpty()) {
            return List.of();
        }
        List<UUID> trainerIds = trainers.stream().map(Trainer::getId).toList();
        Map<UUID, ReviewSummary> summaries = loadReviewSummaries(trainerIds);
        return trainers.stream()
                .map(trainer -> {
                    ReviewSummary summary = summaries.getOrDefault(trainer.getId(), ReviewSummary.EMPTY);
                    return TrainerResponse.of(trainer, summary.averageRating(), summary.reviewCount());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public TrainerResponse findById(UUID id) {
        return toResponse(requireTrainer(id));
    }

    @Transactional(readOnly = true)
    public TrainerResponse findMine(UUID accountId) {
        return toResponse(requireTrainerByAccount(accountId));
    }

    @Transactional(readOnly = true)
    public List<AvailabilityResponse> findPublicAvailability(UUID trainerId, Instant from, Instant to) {
        requireTrainer(trainerId);
        return availabilityRepository
                .findByTrainerIdAndStatusAndStartAtBetweenOrderByStartAtAsc(
                        trainerId, AvailabilityStatus.AVAILABLE, from, to).stream()
                .filter(slot -> slot.getStartAt().isAfter(Instant.now()))
                .map(AvailabilityResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AvailabilityResponse> findMineAvailability(UUID accountId, Instant from, Instant to) {
        Trainer trainer = requireTrainerByAccount(accountId);
        return availabilityRepository.findByTrainerIdAndStartAtBetweenOrderByStartAtAsc(trainer.getId(), from, to)
                .stream().map(AvailabilityResponse::from).toList();
    }

    @Transactional
    public List<AvailabilityResponse> createRecurring(UUID accountId, RecurringAvailabilityRequest request) {
        if (request.endDate().isBefore(request.startDate())) {
            throw new IllegalArgumentException("Ngày kết thúc phải từ ngày bắt đầu trở đi");
        }
        if (!request.startTime().isBefore(request.endTime())) {
            throw new IllegalArgumentException("Giờ bắt đầu phải trước giờ kết thúc");
        }
        if (Duration.between(request.startTime(), request.endTime()).toMinutes() % 60 != 0) {
            throw new IllegalArgumentException("Khoảng khả dụng phải chia hết thành các slot 60 phút");
        }
        if (request.endDate().isAfter(request.startDate().plusYears(1))) {
            throw new IllegalArgumentException("Chỉ có thể tạo lịch lặp trong tối đa 1 năm");
        }
        Trainer trainer = requireTrainerByAccount(accountId);
        List<PTAvailability> created = new ArrayList<>();
        for (LocalDate date = request.startDate(); !date.isAfter(request.endDate()); date = date.plusDays(1)) {
            if (!request.daysOfWeek().contains(date.getDayOfWeek())) continue;
            for (var time = request.startTime(); time.isBefore(request.endTime()); time = time.plusHours(1)) {
                Instant startAt = date.atTime(time).atZone(VIETNAM).toInstant();
                if (!startAt.isAfter(Instant.now())) continue;
                Instant endAt = startAt.plus(PTAvailability.SLOT_DURATION);
                if (!availabilityRepository.existsByTrainerIdAndStartAtLessThanAndEndAtGreaterThan(
                        trainer.getId(), endAt, startAt)) {
                    created.add(availabilityRepository.save(new PTAvailability(trainer, startAt)));
                }
            }
        }
        return created.stream().map(AvailabilityResponse::from).toList();
    }

    @Transactional
    public AvailabilityResponse updateSlot(UUID accountId, UUID slotId, Instant startAt) {
        Trainer trainer = requireTrainerByAccount(accountId);
        PTAvailability slot = requireOwnedSlot(trainer, slotId);
        ensureEditable(slot);
        if (!startAt.isAfter(Instant.now())) throw new IllegalArgumentException("Không thể đặt lịch trong quá khứ");
        if (availabilityRepository.existsByTrainerIdAndIdNotAndStartAtLessThanAndEndAtGreaterThan(
                trainer.getId(), slotId, startAt.plus(PTAvailability.SLOT_DURATION), startAt)) {
            throw new IllegalStateException("Khung giờ mới đã tồn tại");
        }
        slot.updateStartAt(startAt);
        return AvailabilityResponse.from(slot);
    }

    @Transactional
    public void removeSlot(UUID accountId, UUID slotId) {
        Trainer trainer = requireTrainerByAccount(accountId);
        PTAvailability slot = requireOwnedSlot(trainer, slotId);
        ensureEditable(slot);
        availabilityRepository.delete(slot);
    }

    @Transactional
    public AvailabilityResponse blockSlot(UUID accountId, UUID slotId) {
        Trainer trainer = requireTrainerByAccount(accountId);
        PTAvailability slot = requireOwnedSlot(trainer, slotId);
        if (slot.getStatus() == AvailabilityStatus.RESERVED) {
            throw new IllegalStateException("Khung giờ đang có yêu cầu hoặc lịch đã xác nhận");
        }
        slot.setStatus(AvailabilityStatus.BLOCKED);
        return AvailabilityResponse.from(slot);
    }

    @Transactional
    public AvailabilityResponse reopenSlot(UUID accountId, UUID slotId) {
        Trainer trainer = requireTrainerByAccount(accountId);
        PTAvailability slot = requireOwnedSlot(trainer, slotId);
        if (!slot.getStartAt().isAfter(Instant.now())) throw new IllegalStateException("Không thể mở lại khung giờ đã qua");
        if (bookingRepository.existsByAvailabilityIdAndStatusIn(slotId, ACTIVE_BOOKINGS)) {
            throw new IllegalStateException("Khung giờ vẫn còn lịch đang hoạt động");
        }
        slot.setStatus(AvailabilityStatus.AVAILABLE);
        return AvailabilityResponse.from(slot);
    }

    public Trainer requireTrainerByAccount(UUID accountId) {
        return trainerRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ huấn luyện viên"));
    }

    private Trainer requireTrainer(UUID id) {
        return trainerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy huấn luyện viên"));
    }

    private PTAvailability requireOwnedSlot(Trainer trainer, UUID slotId) {
        PTAvailability slot = availabilityRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khung giờ"));
        if (!slot.getTrainer().getId().equals(trainer.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Khung giờ không thuộc huấn luyện viên hiện tại");
        }
        return slot;
    }

    private void ensureEditable(PTAvailability slot) {
        if (slot.getStatus() == AvailabilityStatus.RESERVED
                || bookingRepository.existsByAvailabilityIdAndStatusIn(slot.getId(), ACTIVE_BOOKINGS)) {
            throw new IllegalStateException("Không thể thay đổi khung giờ đang có lịch hoạt động");
        }
    }

    private TrainerResponse toResponse(Trainer trainer) {
        if (trainer.getId() == null) {
            return TrainerResponse.of(trainer, 0, 0);
        }
        ReviewSummary summary = loadReviewSummaries(List.of(trainer.getId()))
                .getOrDefault(trainer.getId(), ReviewSummary.EMPTY);
        return TrainerResponse.of(trainer, summary.averageRating(), summary.reviewCount());
    }

    private Map<UUID, ReviewSummary> loadReviewSummaries(List<UUID> trainerIds) {
        if (trainerIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, ReviewSummary> result = new HashMap<>();
        for (Object[] row : reviewRepository.summarizeByTrainerIds(trainerIds)) {
            UUID trainerId = (UUID) row[0];
            double avg = row[1] instanceof Number n ? n.doubleValue() : 0.0;
            long count = row[2] instanceof Number n ? n.longValue() : 0L;
            result.put(trainerId, new ReviewSummary(avg, count));
        }
        return result;
    }

    private record ReviewSummary(double averageRating, long reviewCount) {
        static final ReviewSummary EMPTY = new ReviewSummary(0.0, 0L);
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String generateEmployeeCode() {
        String code;
        do {
            code = "PT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        } while (trainerRepository.existsByEmployeeCode(code));
        return code;
    }
}
