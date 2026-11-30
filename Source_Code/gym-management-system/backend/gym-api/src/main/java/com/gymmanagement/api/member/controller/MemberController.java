package com.gymmanagement.api.member.controller;

import com.gymmanagement.api.attendance.dto.CheckInRecordResponse;
import com.gymmanagement.api.attendance.service.CheckInService;
import com.gymmanagement.api.measurement.dto.BodyMeasurementResponse;
import com.gymmanagement.api.measurement.service.BodyMeasurementService;
import com.gymmanagement.api.attendance.service.QRCodeService;
import com.gymmanagement.api.booking.repository.BookingRepository;
import com.gymmanagement.api.member.dto.CreateMemberRequest;
import com.gymmanagement.api.member.dto.MemberResponse;
import com.gymmanagement.api.member.dto.UpdateMemberRequest;
import com.gymmanagement.api.member.dto.UpdateMemberStatusRequest;
import com.gymmanagement.api.member.dto.UpdateMemberLockRequest;
import com.gymmanagement.api.member.entity.AccountStatus;
import com.gymmanagement.api.member.entity.MembershipStatus;
import com.gymmanagement.api.member.service.MemberService;
import com.gymmanagement.api.membership.dto.MemberSubscriptionResponse;
import com.gymmanagement.api.membership.service.MemberSubscriptionService;
import com.gymmanagement.api.membership.service.MemberHoldRequestService;
import com.gymmanagement.api.trainer.service.TrainerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import com.gymmanagement.api.member.dto.MemberProfileResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.membership.dto.CreateSubscriptionRequest;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/v1/members")
public class MemberController {
    private final MemberSubscriptionService subscriptionService;
    private final CheckInService checkInService;
    private final BodyMeasurementService measurementService;
    private final MemberService memberService;
    private final QRCodeService qrCodeService;
    private final AppUserRepository appUserRepository;
    private final BookingRepository bookingRepository;
    private final TrainerService trainerService;
    private final MemberHoldRequestService holdRequestService;

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('MEMBER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Lấy thông tin hồ sơ cá nhân hội viên")
    public MemberProfileResponse getMyProfile(Authentication authentication) {
        return memberService.getMyProfile(UUID.fromString(authentication.getName()));
    }

    @GetMapping("/me/check-ins")
    @PreAuthorize("hasAnyRole('MEMBER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Lấy lịch sử check-in của chính hội viên")
    public List<CheckInRecordResponse> getMyCheckIns(Authentication authentication) {
        com.gymmanagement.api.member.entity.Member member = memberService.getMemberEntityByAccountId(UUID.fromString(authentication.getName()));
        return checkInService.findByMember(member.getId());
    }

    @GetMapping("/me/qr-code")
    @PreAuthorize("hasAnyRole('MEMBER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Tạo mã QR động check-in")
    public QRCodeService.QRCodeResponse generateMyQRCode(Authentication authentication) {
        return qrCodeService.generateQRCode(UUID.fromString(authentication.getName()));
    }

    @GetMapping("/me/measurements")
    @PreAuthorize("hasAnyRole('MEMBER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Lấy lịch sử chỉ số cơ thể của chính hội viên")
    public List<BodyMeasurementResponse> getMyMeasurements(Authentication authentication) {
        com.gymmanagement.api.member.entity.Member member = memberService.getMemberEntityByAccountId(UUID.fromString(authentication.getName()));
        return measurementService.findByMember(member.getId());
    }

    public MemberController(
            MemberService memberService,
            MemberSubscriptionService subscriptionService,
            CheckInService checkInService,
            BodyMeasurementService measurementService,
            AppUserRepository appUserRepository,
            QRCodeService qrCodeService,
            BookingRepository bookingRepository,
            TrainerService trainerService,
            MemberHoldRequestService holdRequestService) {
        this.memberService = memberService;
        this.subscriptionService = subscriptionService;
        this.checkInService = checkInService;
        this.measurementService = measurementService;
        this.appUserRepository = appUserRepository;
        this.qrCodeService = qrCodeService;
        this.bookingRepository = bookingRepository;
        this.trainerService = trainerService;
        this.holdRequestService = holdRequestService;
    }

    @PostMapping("/{memberId}/measurements")
    @PreAuthorize("hasRole('TRAINER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "PT nhập chỉ số cơ thể cho hội viên của mình")
    public ResponseEntity<BodyMeasurementResponse> createMemberMeasurement(
            @PathVariable UUID memberId,
            Authentication authentication,
            @Valid @RequestBody com.gymmanagement.api.measurement.dto.CreateBodyMeasurementRequest request) {
        var trainer = trainerService.requireTrainerByAccount(UUID.fromString(authentication.getName()));
        if (!bookingRepository.existsByTrainerIdAndMemberId(trainer.getId(), memberId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Bạn chỉ có thể nhập chỉ số cho hội viên đã tập cùng mình.");
        }
        var member = memberService.getMemberEntityById(memberId);
        var response = measurementService.createMeasurement(member, request, trainer);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Danh sách hội viên")
    public Page<MemberResponse> findAll(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(required = false) MembershipStatus membershipStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        return memberService.findAll(
                query,
                accountStatus,
                membershipStatus,
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/phone-search")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Tìm nhanh hội viên theo đầu số điện thoại")
    public List<MemberResponse> findByPhone(@RequestParam String phone) {
        return memberService.findByPhonePrefix(phone);
    }

    @GetMapping("/{memberId}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Chi tiết hội viên")
    public MemberResponse findById(@PathVariable UUID memberId) {
        return memberService.findById(memberId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Tạo hội viên và tài khoản MEMBER")
    public ResponseEntity<MemberResponse> create(@Valid @RequestBody CreateMemberRequest request) {
        MemberResponse member = memberService.createMember(request);
        return ResponseEntity.created(URI.create("/api/v1/members/" + member.id())).body(member);
    }

    @PutMapping("/{memberId}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Cập nhật hồ sơ hội viên")
    public MemberResponse update(
            @PathVariable UUID memberId, @Valid @RequestBody UpdateMemberRequest request) {
        return memberService.updateMember(memberId, request);
    }

    @PatchMapping("/{memberId}/active-status")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Chuyển trạng thái hoạt động của hội viên")
    public MemberResponse updateActiveStatus(
            @PathVariable UUID memberId, @Valid @RequestBody UpdateMemberStatusRequest request) {
        return memberService.updateActiveStatus(memberId, request.active());
    }

    @PatchMapping("/{memberId}/lock-status")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Khóa hoặc mở khóa tài khoản hội viên vi phạm")
    public MemberResponse updateLockedStatus(
            @PathVariable UUID memberId, @Valid @RequestBody UpdateMemberLockRequest request) {
        return memberService.updateLockedStatus(memberId, request.locked());
    }

    @GetMapping("/{memberId}/subscriptions")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Danh sách gói tập của hội viên")
    public List<MemberSubscriptionResponse> findSubscriptions(@PathVariable UUID memberId) {
        return subscriptionService.findAllByMember(memberId);
    }

    @PostMapping("/{memberId}/hold/end-early")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Kết thúc bảo lưu sớm cho hội viên")
    public com.gymmanagement.api.membership.dto.HoldRequestResponse endHoldEarly(
            @PathVariable UUID memberId) {
        return holdRequestService.endHoldEarly(memberId);
    }

    @GetMapping("/{memberId}/subscriptions/active")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Gói tập đang sử dụng của hội viên")
    public ResponseEntity<MemberSubscriptionResponse> findActiveSubscription(@PathVariable UUID memberId) {
        return subscriptionService.findActiveByMember(memberId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/{memberId}/subscriptions")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Đăng ký gói tập cho hội viên")
    public ResponseEntity<MemberSubscriptionResponse> createSubscription(
            @PathVariable UUID memberId,
            @Valid @RequestBody CreateSubscriptionRequest request,
            Authentication authentication) {
        AppUser currentUser = appUserRepository.findById(UUID.fromString(authentication.getName()))
                .orElse(null);
        MemberSubscriptionResponse response = subscriptionService.createSubscription(
                memberId, request.packageId(), request.startDate(), currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{memberId}/check-ins")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Lịch sử check-in của hội viên")
    public List<CheckInRecordResponse> findCheckIns(@PathVariable UUID memberId) {
        return checkInService.findByMember(memberId);
    }

    @GetMapping("/{memberId}/measurements")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Chỉ số cơ thể của hội viên")
    public List<BodyMeasurementResponse> findMeasurements(@PathVariable UUID memberId) {
        return measurementService.findByMember(memberId);

    }
}
