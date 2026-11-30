package com.gymmanagement.api.chat;

import com.google.genai.Client;
import com.gymmanagement.api.chat.dto.ChatResponse;
import com.gymmanagement.api.chat.service.ChatService;
import com.gymmanagement.api.chat.service.FaqKnowledgeService;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.entity.PackageStatus;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.membership.repository.MembershipPackageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private Client genAiClient;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private MemberSubscriptionRepository subscriptionRepository;

    @Mock
    private MembershipPackageRepository packageRepository;

    @Mock
    private FaqKnowledgeService faqKnowledgeService;

    private ChatService chatService;

    @BeforeEach
    void setUp() {
        chatService = new ChatService(
                null, // client null to test safe fallback
                "gemini-3.5-flash-lite",
                memberRepository,
                subscriptionRepository,
                packageRepository,
                faqKnowledgeService
        );
    }

    @Test
    @DisplayName("Test Case 1: Thao tác nhanh như QR check-in được xử lý qua Deterministic")
    void shouldReturnDeterministicReplyForCheckIn() {
        UUID accountId = UUID.randomUUID();
        when(memberRepository.findByAccountId(accountId)).thenReturn(Optional.empty());
        when(packageRepository.findByStatusOrderByNameAsc(PackageStatus.ACTIVE)).thenReturn(Collections.emptyList());

        ChatResponse response = chatService.getAiResponse(accountId, "Làm sao để check in vậy app?", Collections.emptyList());

        assertThat(response.reply()).contains("Check-in / Out");
    }

    @Test
    @DisplayName("Test Case 7: Khi AI không khả dụng (client null), hệ thống tự động fallback trích xuất gói từ DB")
    void shouldReturnDatabaseFallbackWhenAiClientIsNull() {
        UUID accountId = UUID.randomUUID();
        when(memberRepository.findByAccountId(accountId)).thenReturn(Optional.empty());

        MembershipPackage vipPkg = org.mockito.Mockito.mock(MembershipPackage.class);
        when(vipPkg.getName()).thenReturn("VIP Gold 12 Tháng");
        when(vipPkg.getPackageCode()).thenReturn("VIP_12M");
        when(vipPkg.getPrice()).thenReturn(BigDecimal.valueOf(12000000));
        when(vipPkg.getDurationDays()).thenReturn(365);
        when(vipPkg.getPtSessionsIncluded()).thenReturn(24);
        when(vipPkg.getDescription()).thenReturn("Toàn quyền sử dụng xông hơi, bồn sục jacuzzi và 24 buổi PT.");

        when(packageRepository.findByStatusOrderByNameAsc(PackageStatus.ACTIVE)).thenReturn(List.of(vipPkg));

        ChatResponse response = chatService.getAiResponse(accountId, "Bên mình có gói VIP nào không?", Collections.emptyList());

        assertThat(response.reply()).contains("Hệ thống tư vấn AI đang bận");
        assertThat(response.reply()).contains("VIP Gold 12 Tháng");
        assertThat(response.reply()).contains("12.000.000");
        assertThat(response.reply()).contains("365 ngày");
        assertThat(response.reply()).contains("24 buổi");
        assertThat(response.reply()).contains("Toàn quyền sử dụng xông hơi");
    }

    @Test
    @DisplayName("Kiểm tra câu hỏi tư vấn gói tập (bảng giá, gói nào) không bị chặn cứng, đi tới fallback trích xuất DB")
    void shouldNotInterceptPackageQuestionsWithHardcodedReplies() {
        UUID accountId = UUID.randomUUID();
        when(memberRepository.findByAccountId(accountId)).thenReturn(Optional.empty());

        MembershipPackage basicPkg = org.mockito.Mockito.mock(MembershipPackage.class);
        when(basicPkg.getName()).thenReturn("Gói Cơ Bản 1 Tháng");
        when(basicPkg.getPackageCode()).thenReturn("BASIC_1M");
        when(basicPkg.getPrice()).thenReturn(BigDecimal.valueOf(500000));
        when(basicPkg.getDurationDays()).thenReturn(30);
        when(basicPkg.getPtSessionsIncluded()).thenReturn(0);
        when(basicPkg.getDescription()).thenReturn("Tập luyện tự do không giới hạn khung giờ.");

        when(packageRepository.findByStatusOrderByNameAsc(PackageStatus.ACTIVE)).thenReturn(List.of(basicPkg));

        // Các câu hỏi trước đây từng bị chặn cứng
        String[] questions = {
                "Có những gói tập nào vậy?",
                "Bảng giá gói tập bên mình ra sao?",
                "Tư vấn giá gói tập giúp mình",
                "Gói nào tốt cho người mới bắt đầu?"
        };

        for (String q : questions) {
            ChatResponse response = chatService.getAiResponse(accountId, q, Collections.emptyList());
            // Đảm bảo không bị trả về 1 dòng cố định mà đi vào luồng tư vấn với dữ liệu gói từ DB
            assertThat(response.reply()).contains("Gói Cơ Bản 1 Tháng");
            assertThat(response.reply()).contains("500.000");
        }
    }
}
