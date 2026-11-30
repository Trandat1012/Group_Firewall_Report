package com.gymmanagement.api.member.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.auth.repository.RefreshTokenRepository;
import com.gymmanagement.api.auth.service.TemporaryPasswordGenerator;
import com.gymmanagement.api.auth.service.email.EmailService;
import com.gymmanagement.api.member.entity.AccountStatus;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.entity.MembershipStatus;
import com.gymmanagement.api.member.dto.CreateMemberRequest;
import com.gymmanagement.api.member.dto.MemberResponse;
import com.gymmanagement.api.member.dto.UpdateMemberRequest;
import com.gymmanagement.api.member.dto.MemberProfileResponse;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.shared.cache.AdminLookupCache;
import com.gymmanagement.api.shared.exception.DuplicateResourceException;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gymmanagement.api.measurement.repository.BodyMeasurementRepository;
import com.gymmanagement.api.measurement.entity.BodyMeasurement;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.entity.MemberSubscription;

@Service
public class MemberService {
    private final MemberRepository memberRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final EmailService emailService;
    private final BodyMeasurementRepository measurementRepository;
    private final MemberSubscriptionRepository subscriptionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AdminLookupCache lookupCache;

    public MemberService(
            MemberRepository memberRepository,
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator passwordGenerator,
            EmailService emailService,
            BodyMeasurementRepository measurementRepository,
            MemberSubscriptionRepository subscriptionRepository,
            RefreshTokenRepository refreshTokenRepository) {
        this(memberRepository, userRepository, passwordEncoder, passwordGenerator,
                emailService, measurementRepository, subscriptionRepository,
                refreshTokenRepository, (AdminLookupCache) null);
    }

    @Autowired
    public MemberService(
            MemberRepository memberRepository,
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator passwordGenerator,
            EmailService emailService,
            BodyMeasurementRepository measurementRepository,
            MemberSubscriptionRepository subscriptionRepository,
            RefreshTokenRepository refreshTokenRepository,
            ObjectProvider<AdminLookupCache> lookupCacheProvider) {
        this(memberRepository, userRepository, passwordEncoder, passwordGenerator,
                emailService, measurementRepository, subscriptionRepository,
                refreshTokenRepository,
                lookupCacheProvider == null ? null : lookupCacheProvider.getIfAvailable());
    }

    private MemberService(
            MemberRepository memberRepository,
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator passwordGenerator,
            EmailService emailService,
            BodyMeasurementRepository measurementRepository,
            MemberSubscriptionRepository subscriptionRepository,
            RefreshTokenRepository refreshTokenRepository,
            AdminLookupCache lookupCache) {
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.emailService = emailService;
        this.measurementRepository = measurementRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.lookupCache = lookupCache;
    }

    @Transactional(readOnly = true)
    public MemberProfileResponse getMyProfile(UUID userId) {
        Member member = memberRepository.findByAccountId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng hoặc tài khoản không phải hội viên"));
        BodyMeasurement latestMeasurement = measurementRepository
                .findFirstByMemberIdOrderByMeasuredAtDesc(member.getId())
                .orElse(null);
        
        List<MemberSubscription> activeSubscriptions = subscriptionRepository.findByMemberIdAndStatusInOrderByEndDateDesc(
                member.getId(), 
                List.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.ON_HOLD));
        MemberSubscription activeSub = activeSubscriptions.stream()
                .filter(item -> item.getStatus() == SubscriptionStatus.ON_HOLD)
                .findFirst()
                .orElseGet(() -> activeSubscriptions.stream().findFirst().orElse(null));
                
        return MemberProfileResponse.from(member, latestMeasurement, activeSub);
    }

    @Transactional
    public MemberResponse createMember(CreateMemberRequest request) {
        String phone = request.phone().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String citizenId = cleanOptional(request.citizenId());
        ensureUniqueForCreate(phone, email, citizenId);

        String temporaryPassword = passwordGenerator.generate();
        try {
            AppUser account = userRepository.saveAndFlush(new AppUser(
                    phone,
                    email,
                    passwordEncoder.encode(temporaryPassword),
                    UserRole.MEMBER,
                    true));
            account.setDisplayName(request.fullName().trim());
            Member member = memberRepository.saveAndFlush(new Member(
                    request.fullName().trim(),
                    phone,
                    email,
                    request.birthDate(),
                    request.gender(),
                    citizenId,
                    cleanOptional(request.address()),
                    cleanOptional(request.avatarUrl()),
                    account));
            emailService.sendTemporaryPassword(
                    email, member.getFullName(), phone, temporaryPassword);
            return MemberResponse.from(member);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException(
                    "Số điện thoại, email hoặc CCCD đã được sử dụng.", exception);
        }
    }

    @Transactional(readOnly = true)
    public Page<MemberResponse> findAll(
            String query,
            AccountStatus accountStatus,
            MembershipStatus membershipStatus,
            Pageable pageable) {
        Page<Member> members = memberRepository.findAll(
                buildSpecification(query, accountStatus, membershipStatus), pageable);
        if (members.isEmpty()) {
            return members.map(MemberResponse::from);
        }
        List<UUID> memberIds = members.getContent().stream().map(Member::getId).toList();
        Map<UUID, MemberSubscription> currentByMember = new LinkedHashMap<>();
        subscriptionRepository.findCurrentForMembers(
                        memberIds, List.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.ON_HOLD))
                .forEach(subscription -> currentByMember.merge(
                        subscription.getMember().getId(), subscription,
                        (current, candidate) -> candidate.getStatus() == SubscriptionStatus.ON_HOLD
                                && current.getStatus() != SubscriptionStatus.ON_HOLD
                                        ? candidate : current));
        return members.map(member -> MemberResponse.from(member, currentByMember.get(member.getId())));
    }

    @Transactional(readOnly = true)
    public MemberResponse findById(UUID memberId) {
        return toResponse(findMember(memberId));
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> findByPhonePrefix(String phone) {
        if (phone == null || phone.replaceAll("\\s+", "").length() < 3) {
            return List.of();
        }
        return memberRepository
                .findTop8ByPhoneStartingWithOrderByFullNameAsc(phone.replaceAll("\\s+", ""))
                .stream()
                .map(MemberResponse::from)
                .toList();
    }

    @Transactional
    public MemberResponse updateMember(UUID memberId, UpdateMemberRequest request) {
        Member member = findMember(memberId);
        AppUser account = member.getAccount();
        String phone = request.phone().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String citizenId = cleanOptional(request.citizenId());

        if (userRepository.existsByPhoneAndIdNot(phone, account.getId())) {
            throw new DuplicateResourceException("Số điện thoại đã được sử dụng.");
        }
        if (userRepository.existsByEmailAndIdNot(email, account.getId())) {
            throw new DuplicateResourceException("Email đã được sử dụng.");
        }
        if (citizenId != null && memberRepository.existsByCitizenIdAndIdNot(citizenId, memberId)) {
            throw new DuplicateResourceException("CCCD đã được sử dụng.");
        }

        account.setPhone(phone);
        account.setEmail(email);
        account.setDisplayName(request.fullName().trim());
        member.updateProfile(
                request.fullName().trim(),
                phone,
                email,
                request.birthDate(),
                request.gender(),
                citizenId,
                cleanOptional(request.address()),
                cleanOptional(request.avatarUrl()),
                cleanOptional(request.notes()));
        return MemberResponse.from(member);
    }

    @Transactional
    public MemberResponse updateActiveStatus(UUID memberId, boolean active) {
        Member member = findMember(memberId);
        member.setActive(active);
        if (lookupCache != null) lookupCache.evictAccount(member.getAccount().getId());
        return MemberResponse.from(member);
    }

    private void ensureUniqueForCreate(String phone, String email, String citizenId) {
        if (userRepository.existsByPhone(phone)) {
            throw new DuplicateResourceException("Số điện thoại đã được sử dụng.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email đã được sử dụng.");
        }
        if (citizenId != null && memberRepository.existsByCitizenId(citizenId)) {
            throw new DuplicateResourceException("CCCD đã được sử dụng.");
        }
    }

    private Member findMember(UUID memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội viên."));
    }

    public Member getMemberEntityByAccountId(UUID accountId) {
        return memberRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội viên."));
    }

    @Transactional
    public MemberResponse updateLockedStatus(UUID memberId, boolean locked) {
        Member member = findMember(memberId);
        AppUser account = member.getAccount();
        if (account.isLocked() != locked) {
            account.setLocked(locked);
            if (locked) {
                account.invalidateCredentials();
                refreshTokenRepository.deleteByUserId(account.getId());
            }
        }
        if (lookupCache != null) lookupCache.evictAccount(account.getId());
        return MemberResponse.from(member);
    }

    public Member getMemberEntityById(UUID memberId) {
        return findMember(memberId);
    }

    private Specification<Member> buildSpecification(
            String query, AccountStatus accountStatus, MembershipStatus membershipStatus) {
        var specifications = new ArrayList<Specification<Member>>();
        if (query != null && !query.isBlank()) {
            String keyword = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
            specifications.add((root, criteriaQuery, builder) -> builder.or(
                    builder.like(builder.lower(root.get("fullName")), keyword),
                    builder.like(builder.lower(root.get("phone")), keyword),
                    builder.like(builder.lower(root.get("email")), keyword),
                    builder.like(builder.lower(root.get("citizenId")), keyword)));
        }
        if (accountStatus != null) {
            specifications.add(accountStatusSpecification(accountStatus));
        }
        if (membershipStatus != null) {
            specifications.add(membershipStatusSpecification(membershipStatus));
        }
        return Specification.allOf(specifications);
    }

    private Specification<Member> accountStatusSpecification(AccountStatus status) {
        return (root, query, builder) -> {
            var account = root.join("account");
            return switch (status) {
                case ACTIVE -> builder.and(builder.isTrue(account.get("enabled")),
                        builder.isFalse(account.get("locked")));
                case LOCKED -> builder.or(builder.isFalse(account.get("enabled")),
                        builder.isTrue(account.get("locked")));
            };
        };
    }

    private Specification<Member> membershipStatusSpecification(MembershipStatus status) {
        LocalDate today = LocalDate.now();
        return (root, query, builder) -> switch (status) {
            case NO_PACKAGE -> builder.isNull(root.get("membershipEndDate"));
            case ACTIVE -> builder.greaterThan(root.get("membershipEndDate"), today.plusDays(7));
            case EXPIRING_SOON -> builder.between(root.get("membershipEndDate"), today, today.plusDays(7));
            case EXPIRED -> builder.lessThan(root.get("membershipEndDate"), today);
        };
    }

    private String cleanOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private MemberResponse toResponse(Member member) {
        List<MemberSubscription> subscriptions = subscriptionRepository
                .findByMemberIdAndStatusInOrderByEndDateDesc(
                        member.getId(), List.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.ON_HOLD));
        MemberSubscription subscription = subscriptions.stream()
                .filter(item -> item.getStatus() == SubscriptionStatus.ON_HOLD)
                .findFirst()
                .orElseGet(() -> subscriptions.stream().findFirst().orElse(null));
        return MemberResponse.from(member, subscription);
    }
}
