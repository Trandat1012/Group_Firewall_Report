package com.gymmanagement.api.chat.service;

import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.member.repository.MemberRepository;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.membership.entity.PackageStatus;
import com.gymmanagement.api.membership.entity.SubscriptionStatus;
import com.gymmanagement.api.membership.repository.MemberSubscriptionRepository;
import com.gymmanagement.api.membership.repository.MembershipPackageRepository;
import com.gymmanagement.api.chat.dto.ChatResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {

    private final Client genAiClient;
    private final String modelName;
    private final MemberRepository memberRepository;
    private final MemberSubscriptionRepository subscriptionRepository;
    private final MembershipPackageRepository packageRepository;
    private final FaqKnowledgeService faqKnowledgeService;

    private static final String SYSTEM_KNOWLEDGE = """
            Bạn là Chuyên viên tư vấn ảo của hệ thống phòng gym PulseFit.
            Nhiệm vụ trọng tâm của bạn là tư vấn các gói tập, báo giá, thời hạn, ưu đãi, dịch vụ phòng gym và hỗ trợ khách hàng đăng ký hội viên mới.
            
            --- NGUYÊN TẮC QUAN TRỌNG VỀ PHẠM VI TƯ VẤN ---
            1. Bạn là Chatbot TƯ VẤN (tư vấn gói tập, giá dịch vụ, thông tin phòng tập, quyền lợi).
            2. Giờ mở cửa của phòng gym PulseFit: Mở cửa từ 5g30 sáng đến 23g khuya tất cả các ngày trong tuần (kể cả ngày lễ). Khi khách hỏi về giờ mở cửa/đóng cửa, luôn trả lời từ 5g30 sáng đến 23g khuya.
            3. Bạn KHÔNG hỗ trợ hướng dẫn chi tiết các thao tác nghiệp vụ nội bộ của app (như đặt lịch PT, xem số buổi còn lại, hủy lịch PT, quét mã QR check-in/out, bảo lưu thẻ).
            4. Nếu khách hàng hỏi về các thao tác hoặc tính năng nội bộ trong app (đặt lịch PT, xem số buổi còn lại, xem gói tập cá nhân, bảo lưu thẻ...):
               Hãy giải thích rằng đây là các tính năng dành cho Hội viên chính thức và yêu cầu người dùng phải ĐĂNG NHẬP vào ứng dụng để sử dụng.
            5. Trả lời bằng tiếng Việt, ngắn gọn, súc tích (từ 2 - 4 câu), lịch sự, thân thiện và trung thực theo dữ liệu hệ thống.
            """;

    public ChatService(@org.springframework.lang.Nullable Client genAiClient,
                       @Qualifier("geminiModelName") String modelName,
                       MemberRepository memberRepository,
                       MemberSubscriptionRepository subscriptionRepository,
                       MembershipPackageRepository packageRepository,
                       FaqKnowledgeService faqKnowledgeService) {
        this.genAiClient = genAiClient;
        this.modelName = modelName;
        this.memberRepository = memberRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.packageRepository = packageRepository;
        this.faqKnowledgeService = faqKnowledgeService;
    }

    @Transactional(readOnly = true)
    public ChatResponse getAiResponse(UUID accountId, String userMessage, List<com.gymmanagement.api.chat.dto.ChatRequest.HistoryItem> history) {
        Member member = accountId != null ? memberRepository.findByAccountId(accountId).orElse(null) : null;
        var activePackages = packageRepository.findByStatusOrderByNameAsc(PackageStatus.ACTIVE);
        var subscriptionOpt = member == null
                ? java.util.Optional.<MemberSubscription>empty()
                : subscriptionRepository.findFirstByMemberIdAndStatusOrderByEndDateDesc(member.getId(), SubscriptionStatus.ACTIVE);

        // Tầng 1: Deterministic — chỉ giữ lại các thao tác nhanh về app, không chặn câu hỏi tư vấn
        var deterministicReply = deterministicReply(userMessage, subscriptionOpt.orElse(null));
        if (deterministicReply != null) return new ChatResponse(deterministicReply, null, null);

        // Tầng 2 (Thay thế FAQ cũ): Toàn bộ tri thức nghiệp vụ đã được chuyển vào prompts/Context.md
        // để Gemini AI phân tích câu hỏi và trả lời thông minh, tự nhiên theo đúng ngữ cảnh thực tế.

        // Tầng 3: Google Gen AI SDK — tư vấn thông minh dựa trên dữ liệu DB và Context.md
        // Xây dựng System Instruction kết hợp quy tắc + dữ liệu gói tập từ DB + thông tin hội viên
        StringBuilder contextBuilder = new StringBuilder(SYSTEM_KNOWLEDGE)
                .append("\n\n")
                .append(ChatbotScenario.RULES);

        // Phase 2 - Step 2.2: Context Builder — nạp dữ liệu gói tập từ DB
        contextBuilder.append("\n--- DANH SÁCH CÁC GÓI TẬP ĐANG BÁN (DỮ LIỆU THỰC TẾ TỪ DATABASE) ---\n");
        if (activePackages.isEmpty()) {
            contextBuilder.append("- Hiện tại chưa có gói tập nào đang mở bán.\n");
        } else {
            for (var pkg : activePackages) {
                contextBuilder.append("- **").append(pkg.getName()).append("** (Mã: ").append(pkg.getPackageCode()).append(")\n")
                              .append("  + Giá: ").append(formatPrice(pkg.getPrice())).append("\n")
                              .append("  + Thời hạn: ").append(pkg.getDurationDays()).append(" ngày\n")
                              .append("  + Số buổi PT đi kèm: ").append(pkg.getPtSessionsIncluded()).append(" buổi\n")
                              .append("  + Chi tiết quyền lợi: ").append(pkg.getDescription()).append("\n\n");
            }
        }

        // Phase 2 - Step 2.3: Thông tin hội viên hiện tại
        if (member != null) {
            contextBuilder.append("\n--- THÔNG TIN HỘI VIÊN ĐANG CHAT ---\n");
            contextBuilder.append("- Tên hội viên: ").append(member.getFullName()).append("\n");
            if (subscriptionOpt.isPresent()) {
                MemberSubscription sub = subscriptionOpt.get();
                contextBuilder.append("- Gói tập đang sử dụng: ").append(sub.getMembershipPackage().getName()).append("\n");
                contextBuilder.append("- Ngày bắt đầu: ").append(sub.getStartDate()).append("\n");
                contextBuilder.append("- Ngày hết hạn: ").append(sub.getEndDate()).append("\n");
            } else {
                contextBuilder.append("- Trạng thái gói tập: Chưa có gói tập nào đang kích hoạt.\n");
            }
        }

        return callGeminiSdk(contextBuilder.toString(), userMessage, history, activePackages);
    }

    /**
     * Gọi Google Gemini API thông qua SDK chính thức com.google.genai.
     * System Instruction được tách riêng hoàn toàn khỏi contents người dùng
     * để ngăn chặn Prompt Injection.
     */
    private ChatResponse callGeminiSdk(String systemInstructionText, String userMessage,
                                       List<com.gymmanagement.api.chat.dto.ChatRequest.HistoryItem> history,
                                       List<MembershipPackage> activePackages) {
        // Kiểm tra Client có khả dụng không (API Key có được cấu hình không)
        if (genAiClient == null) {
            return buildFallbackPackageAdvice(activePackages, userMessage);
        }

        try {
            // 1. Tạo System Instruction sử dụng Content + Part (chuẩn SDK)
            Content systemInstruction = Content.builder()
                    .parts(List.of(Part.fromText(systemInstructionText)))
                    .build();

            GenerateContentConfig config = GenerateContentConfig.builder()
                    .systemInstruction(systemInstruction)
                    .temperature(0.5f)
                    .maxOutputTokens(350)
                    .build();

            // 2. Xây dựng danh sách Contents (lịch sử chat + tin nhắn hiện tại)
            List<Content> contents = new ArrayList<>();
            if (history != null) {
                for (var item : history) {
                    contents.add(Content.builder()
                            .role("user".equals(item.role()) ? "user" : "model")
                            .parts(List.of(Part.fromText(item.text())))
                            .build());
                }
            }
            contents.add(Content.builder()
                    .role("user")
                    .parts(List.of(Part.fromText(userMessage)))
                    .build());

            // 3. Gọi model thông qua SDK
            GenerateContentResponse response = genAiClient.models.generateContent(
                    modelName,
                    contents,
                    config
            );

            String replyText = response.text();
            if (replyText == null || replyText.isBlank()) {
                return buildFallbackPackageAdvice(activePackages, userMessage);
            }

            return new ChatResponse(replyText, null, null);

        } catch (Exception e) {
            System.err.println("Google Gen AI SDK Error: " + e.getMessage());
            e.printStackTrace();
            return buildFallbackPackageAdvice(activePackages, userMessage);
        }
    }

    /**
     * Phase 5 - Cơ chế Fallback: Khi AI không khả dụng, tự động render
     * bảng giá gói tập từ Database để trả lời hội viên.
     */
    private ChatResponse buildFallbackPackageAdvice(List<MembershipPackage> packages, String userMessage) {
        if (packages == null || packages.isEmpty()) {
            return new ChatResponse("Mình có thể hỗ trợ về gói tập, PT, bảo lưu và QR. "
                    + "Hệ thống tư vấn AI hiện chưa được cấu hình. Bạn vui lòng liên hệ lễ tân để được hỗ trợ.", null, null);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Hệ thống tư vấn AI đang bận. Dưới đây là **bảng giá và chi tiết các gói tập** hiện có tại phòng gym để bạn tham khảo:\n\n");

        for (var pkg : packages) {
            sb.append("**").append(pkg.getName()).append("**\n")
              .append("- Giá: ").append(formatPrice(pkg.getPrice())).append("\n")
              .append("- Thời hạn: ").append(pkg.getDurationDays()).append(" ngày\n")
              .append("- Số buổi PT: ").append(pkg.getPtSessionsIncluded()).append(" buổi\n")
              .append("- Mô tả: ").append(pkg.getDescription()).append("\n\n");
        }

        sb.append("Bạn vui lòng liên hệ lễ tân để được tư vấn chuyên sâu hơn nhé!");
        return new ChatResponse(sb.toString(), null, null);
    }

    /**
     * Phase 3 — Deterministic Reply: Chỉ giữ lại các hướng dẫn thao tác app nhanh.
     * ĐÃ LOẠI BỎ: Bắt từ khóa "goi nao", "danh sach goi", "bang gia", "gia goi", "goi tap"
     * và logic extractBudget() để nhường toàn quyền tư vấn gói tập cho Gemini AI.
     */
    private String deterministicReply(String message, MemberSubscription subscription) {
        String cleanMessage = message.replaceAll("\\[[^\\]]*\\]", "").trim();
        String query = normalize(cleanMessage);

        // Câu hỏi về giờ mở cửa, đóng cửa, thời gian hoạt động
        if (hasAny(query, "mo cua", "dong cua", "gio mo", "gio dong", "gio hoat dong", "gio tap", "may gio", "gio lam viec")) {
            return "Phòng gym PulseFit mở cửa từ 5g30 sáng đến 23g khuya tất cả các ngày trong tuần (kể cả ngày lễ) bạn nhé!";
        }

        // Nếu người dùng hỏi về gói tập, danh sách gói, giá cả, chi phí -> nhường 100% cho AI tư vấn từ DB!
        if (hasAny(query, "goi", "gia", "phi", "bao nhieu", "danh sach", "co nhung", "dang ban", "tu van")) {
            return null;
        }

        if (hasAny(query, "xin chao", "chao", "hello", "ban giup duoc gi")) {
            return "Chào bạn! Mình là Trợ lý tư vấn của PulseFit Gym. Mình có thể hỗ trợ tư vấn các gói tập, báo giá và thông tin dịch vụ phòng tập. Bạn đang quan tâm đến gói tập nào bên mình?";
        }
        if (hasAny(query, "dat pt", "dat lich pt", "book pt", "huy lich", "huy buoi", "doi lich", "doi pt")) {
            return "Tính năng đặt và quản lý lịch tập với Huấn luyện viên (PT) dành riêng cho Hội viên trong ứng dụng. Bạn vui lòng **Đăng nhập** vào tài khoản để sử dụng tính năng này nhé!";
        }
        if (hasAny(query, "so buoi con lai", "con bao nhieu buoi", "con may buoi", "so buoi pt")) {
            return "Để kiểm tra số buổi tập PT còn lại, bạn vui lòng **Đăng nhập** vào tài khoản trên ứng dụng và kiểm tra tại mục Tài khoản > Gói tập của tôi nhé!";
        }
        if (hasAny(query, "qr", "check in", "check-in", "check out", "check-out")) {
            return "Mã QR ra vào phòng tập (Check-in / Out) dành cho Hội viên đang có gói tập kích hoạt. Bạn vui lòng **Đăng nhập** vào ứng dụng để lấy mã QR tại Trang chủ nhé!";
        }
        if (hasAny(query, "bao luu", "tam nghi", "di cong tac")) {
            return "Yêu cầu bảo lưu gói tập là tính năng trong ứng dụng dành cho Hội viên. Bạn hãy **Đăng nhập** vào tài khoản và vào mục Tài khoản để gửi yêu cầu nhé!";
        }
        if (hasAny(query, "huy the")) {
            return "Hệ thống hiện không hỗ trợ hội viên tự hủy gói tập trên ứng dụng. Nếu bạn chỉ tạm nghỉ một thời gian, bạn có thể dùng tính năng **Bảo lưu gói tập** hoặc liên hệ trực tiếp quầy Lễ tân để được hỗ trợ nhé!";
        }
        if (hasAny(query, "goi cua toi", "goi dang dung", "het han khi nao", "han su dung")) {
            if (subscription == null) {
                return "Bạn cần **Đăng nhập** vào tài khoản Hội viên để kiểm tra gói tập cá nhân. Nếu bạn chưa có gói tập, mình có thể tư vấn bảng giá gói tập cho bạn ngay nhé!";
            }
            return "Bạn đang dùng gói %s, từ %s đến %s. Bạn cũng có thể xem chi tiết tại mục Tài khoản sau khi đăng nhập."
                    .formatted(subscription.getMembershipPackage().getName(), subscription.getStartDate(), subscription.getEndDate());
        }
        if (hasAny(query, "dia chi", "hotline", "ngay le")) {
            return "PulseFit Gym mở cửa từ 5g30 sáng đến 23g khuya tất cả các ngày trong tuần (kể cả ngày lễ). Quầy lễ tân luôn sẵn sàng hỗ trợ bạn trực tiếp tại cơ sở!";
        }
        return null;
    }

    private String formatPrice(BigDecimal amount) {
        return String.format(Locale.forLanguageTag("vi-VN"), "%,.0fđ", amount);
    }

    private boolean hasAny(String value, String... keywords) {
        for (String keyword : keywords) if (value.contains(keyword)) return true;
        return false;
    }

    private String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim();
    }
}
