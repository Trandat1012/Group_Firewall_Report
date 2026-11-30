package com.gymmanagement.api.payment.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.membership.repository.MembershipPackageRepository;
import com.gymmanagement.api.notification.service.NotificationService;
import com.gymmanagement.api.payment.config.PaymentConfig;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.*;

@Service
public class PaymentService {
    private final PaymentConfig paymentConfig;
    private final MemberSubscriptionRepository subscriptionRepository;
    private final MembershipPackageRepository packageRepository;
    private final MemberRepository memberRepository;
    private final AppUserRepository userRepository;
    private final NotificationService notificationService;

    public PaymentService(
            PaymentConfig paymentConfig,
            MemberSubscriptionRepository subscriptionRepository,
            MembershipPackageRepository packageRepository,
            MemberRepository memberRepository,
            AppUserRepository userRepository,
            NotificationService notificationService) {
        this.paymentConfig = paymentConfig;
        this.subscriptionRepository = subscriptionRepository;
        this.packageRepository = packageRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public String createPaymentUrl(UUID packageId, UUID memberAccountId, HttpServletRequest request) {
        Member member = memberRepository.findByAccountId(memberAccountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hội viên"));
        
        MembershipPackage membershipPackage = packageRepository.findById(packageId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy gói tập"));

        AppUser account = userRepository.findById(memberAccountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));

        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        LocalDate startDate = today;
        LocalDate endDate = startDate.plusDays(membershipPackage.getDurationDays() - 1L);

        subscriptionRepository.findByMemberIdOrderByStartDateDesc(member.getId()).stream()
                .filter(item -> item.getStatus() == SubscriptionStatus.PENDING)
                .forEach(subscriptionRepository::delete);
        
        MemberSubscription pendingSub = new MemberSubscription(
                member, membershipPackage, account, startDate, endDate, SubscriptionStatus.PENDING);
        pendingSub = subscriptionRepository.save(pendingSub);

        long amount = membershipPackage.getPrice().longValue() * 100;
        // VNPay documents vnp_TxnRef as an alphanumeric value. A UUID with dashes
        // can be accepted by the first page but rejected later by the bank flow.
        String vnp_TxnRef = pendingSub.getId().toString().replace("-", "");
        String vnp_IpAddr = paymentConfig.getIpAddress(request);
        
        Map<String, String> vnp_Params = new HashMap<>();
        vnp_Params.put("vnp_Version", "2.1.0");
        vnp_Params.put("vnp_Command", "pay");
        vnp_Params.put("vnp_TmnCode", paymentConfig.getTmnCode());
        vnp_Params.put("vnp_Amount", String.valueOf(amount));
        vnp_Params.put("vnp_CurrCode", "VND");
        vnp_Params.put("vnp_TxnRef", vnp_TxnRef);
        // VNPay requires unsigned Vietnamese text without special characters here.
        vnp_Params.put("vnp_OrderInfo", "Thanh toan goi tap " + vnp_TxnRef);
        vnp_Params.put("vnp_OrderType", "other");
        vnp_Params.put("vnp_Locale", "vn");
        vnp_Params.put("vnp_ReturnUrl", paymentConfig.resolveReturnUrl(request));
        vnp_Params.put("vnp_IpAddr", vnp_IpAddr);

        Calendar cld = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        SimpleDateFormat formatter = new SimpleDateFormat("yyyyMMddHHmmss");
        String vnp_CreateDate = formatter.format(cld.getTime());
        vnp_Params.put("vnp_CreateDate", vnp_CreateDate);

        cld.add(Calendar.MINUTE, 15);
        String vnp_ExpireDate = formatter.format(cld.getTime());
        vnp_Params.put("vnp_ExpireDate", vnp_ExpireDate);

        List<String> fieldNames = new ArrayList<>(vnp_Params.keySet());
        Collections.sort(fieldNames);
        StringBuilder hashData = new StringBuilder();
        StringBuilder query = new StringBuilder();
        
        try {
            Iterator<String> itr = fieldNames.iterator();
            while (itr.hasNext()) {
                String fieldName = itr.next();
                String fieldValue = vnp_Params.get(fieldName);
                if ((fieldValue != null) && (fieldValue.length() > 0)) {
                    hashData.append(fieldName);
                    hashData.append('=');
                    hashData.append(URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII.toString()));
                    query.append(URLEncoder.encode(fieldName, StandardCharsets.US_ASCII.toString()));
                    query.append('=');
                    query.append(URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII.toString()));
                    if (itr.hasNext()) {
                        query.append('&');
                        hashData.append('&');
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Không thể mã hóa thông tin thanh toán", e);
        }

        String queryUrl = query.toString();
        String vnp_SecureHash = paymentConfig.hmacSHA512(paymentConfig.getHashSecret(), hashData.toString());
        queryUrl += "&vnp_SecureHash=" + vnp_SecureHash;
        return paymentConfig.getPayUrl() + "?" + queryUrl;
    }

    @Transactional
    public boolean processReturn(Map<String, String> queryParams) {
        String vnp_SecureHash = queryParams.get("vnp_SecureHash");
        if (vnp_SecureHash == null) return false;

        Map<String, String> params = new HashMap<>(queryParams);
        params.remove("vnp_SecureHash");
        params.remove("vnp_SecureHashType");

        List<String> fieldNames = new ArrayList<>(params.keySet());
        Collections.sort(fieldNames);
        StringBuilder hashData = new StringBuilder();
        try {
            Iterator<String> itr = fieldNames.iterator();
            while (itr.hasNext()) {
                String fieldName = itr.next();
                String fieldValue = params.get(fieldName);
                if ((fieldValue != null) && (fieldValue.length() > 0)) {
                    hashData.append(fieldName);
                    hashData.append('=');
                    hashData.append(URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII.toString()));
                    if (itr.hasNext()) {
                        hashData.append('&');
                    }
                }
            }
        } catch (Exception e) {
            return false;
        }

        String signValue = paymentConfig.hmacSHA512(paymentConfig.getHashSecret(), hashData.toString());
        if (!signValue.equalsIgnoreCase(vnp_SecureHash)) {
            return false;
        }

        String responseCode = queryParams.get("vnp_ResponseCode");
        String transactionStatus = queryParams.get("vnp_TransactionStatus");
        String txnRef = queryParams.get("vnp_TxnRef");

        if (!paymentConfig.getTmnCode().equals(queryParams.get("vnp_TmnCode"))
                || !"00".equals(responseCode)
                || !"00".equals(transactionStatus)
                || txnRef == null) {
            return false;
        }

        UUID subscriptionId;
        try {
            subscriptionId = parseTransactionReference(txnRef);
        } catch (IllegalArgumentException exception) {
            return false;
        }

        MemberSubscription sub = subscriptionRepository.findById(subscriptionId).orElse(null);
        if (sub != null && sub.getStatus() == SubscriptionStatus.PENDING) {
            long expectedAmount = sub.getMembershipPackage().getPrice().longValue() * 100;
            if (!String.valueOf(expectedAmount).equals(queryParams.get("vnp_Amount"))) {
                return false;
            }

            Member member = sub.getMember();
            MemberSubscription activeSubscription = subscriptionRepository
                    .findByMemberIdOrderByStartDateDesc(member.getId()).stream()
                    .filter(item -> !item.getId().equals(sub.getId()))
                    .filter(item -> item.getStatus() != SubscriptionStatus.PENDING)
                    .findFirst()
                    .orElse(null);
            if (activeSubscription == null) {
                sub.setStatus(SubscriptionStatus.ACTIVE);
                subscriptionRepository.save(sub);
            } else {
                activeSubscription.renew(
                        sub.getMembershipPackage(),
                        sub.getCreatedBy(),
                        sub.getStartDate(),
                        sub.getEndDate());
                subscriptionRepository.save(activeSubscription);
                subscriptionRepository.delete(sub);
            }
            member.setMembershipEndDate(sub.getEndDate());
            memberRepository.save(member);
            notificationService.sendSystemNotification(
                    member.getAccount(),
                    "Đăng ký gói tập thành công",
                    String.format(
                            "Bạn đã đăng ký thành công gói %s. Thời hạn sử dụng từ %s đến %s.",
                            sub.getMembershipPackage().getName(),
                            sub.getStartDate(),
                            sub.getEndDate()));
            return true;
        }
        return false;
    }

    private UUID parseTransactionReference(String txnRef) {
        if (txnRef.length() == 32) {
            String dashed = txnRef.substring(0, 8) + "-"
                    + txnRef.substring(8, 12) + "-"
                    + txnRef.substring(12, 16) + "-"
                    + txnRef.substring(16, 20) + "-"
                    + txnRef.substring(20);
            return UUID.fromString(dashed);
        }
        // Backward compatibility for payment URLs generated before the compact
        // transaction reference was introduced.
        return UUID.fromString(txnRef);
    }
}
