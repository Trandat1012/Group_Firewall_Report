package com.gymmanagement.api.membership.service;

import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.dto.HoldRequestResponse;
import com.gymmanagement.api.membership.dto.SubmitHoldRequestRequest;
import com.gymmanagement.api.membership.entity.HoldRequest;
import com.gymmanagement.api.membership.entity.HoldRequestStatus;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.HoldRequestRepository;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import java.util.List;
import java.time.LocalDate;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberHoldRequestService {

    private final MemberRepository memberRepository;
    private final MemberSubscriptionRepository subscriptionRepository;
    private final HoldRequestRepository holdRequestRepository;

    public MemberHoldRequestService(MemberRepository memberRepository,
                                    MemberSubscriptionRepository subscriptionRepository,
                                    HoldRequestRepository holdRequestRepository) {
        this.memberRepository = memberRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.holdRequestRepository = holdRequestRepository;
    }

    @Transactional
    public HoldRequestResponse submitHoldRequest(UUID accountId, SubmitHoldRequestRequest request) {
        Member member = memberRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội viên"));

        MemberSubscription subscription = subscriptionRepository
                .findFirstByMemberIdAndStatusOrderByEndDateDesc(
                        member.getId(), SubscriptionStatus.ON_HOLD)
                .or(() -> subscriptionRepository
                        .findFirstByMemberIdAndStatusOrderByEndDateDesc(
                                member.getId(), SubscriptionStatus.ACTIVE))
                .orElseThrow(() -> new ResourceNotFoundException("Không có gói tập đang hoạt động"));

        if (subscription.getStatus() == SubscriptionStatus.ON_HOLD) {
            throw new IllegalStateException(
                    "Gói tập đang được bảo lưu, bạn không thể gửi thêm yêu cầu mới");
        }

        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        if (request.startDate().isBefore(today)) {
            throw new IllegalArgumentException("Ngày bắt đầu bảo lưu không được nằm trong quá khứ");
        }
        if (request.startDate().isAfter(subscription.getEndDate())) {
            throw new IllegalArgumentException("Ngày bắt đầu bảo lưu phải nằm trong thời hạn gói tập");
        }
        boolean hasOpenRequest = holdRequestRepository
                .findBySubscriptionMemberIdOrderBySubmittedAtDesc(member.getId()).stream()
                .filter(existing -> existing.getSubscription().getId().equals(subscription.getId()))
                .anyMatch(existing -> existing.getStatus() == HoldRequestStatus.PENDING
                        || (existing.getStatus() == HoldRequestStatus.APPROVED
                        && !existing.isEndedEarly()
                        && !existing.getRequestedEndDate().isBefore(today)));
        if (hasOpenRequest) {
            throw new IllegalStateException(
                    "Gói tập đã có yêu cầu bảo lưu đang chờ duyệt");
        }

        HoldRequest holdRequest = new HoldRequest(
                subscription,
                request.startDate(),
                request.endDate(),
                request.reason().trim()
        );

        holdRequestRepository.save(holdRequest);
        return HoldRequestResponse.from(holdRequest);
    }

    @Transactional(readOnly = true)
    public List<HoldRequestResponse> getMyHoldRequests(UUID accountId) {
        Member member = memberRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội viên"));

        return holdRequestRepository.findBySubscriptionMemberIdOrderBySubmittedAtDesc(member.getId())
                .stream()
                .map(HoldRequestResponse::from)
                .collect(Collectors.toList());
    }

    @Transactional
    public HoldRequestResponse endHoldEarly(UUID memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội viên"));
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        HoldRequest request = holdRequestRepository
                .findBySubscriptionMemberIdOrderBySubmittedAtDesc(memberId)
                .stream()
                .filter(item -> item.getStatus() == HoldRequestStatus.APPROVED)
                .filter(item -> !item.isEndedEarly())
                .filter(item -> !today.isAfter(item.getRequestedEndDate()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Hội viên không có gói tập đang trong thời gian bảo lưu"));
        request.endEarly(today, Instant.now());
        member.setMembershipEndDate(request.getSubscription().getEndDate());
        holdRequestRepository.save(request);
        return HoldRequestResponse.from(request);
    }
}
