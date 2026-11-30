package com.gymmanagement.api.chat.service;

import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Product-approved rules for answers not derivable from live database data.
 * <p>
 * Nội dung prompt được phân tách và mapping từ 4 file Markdown trong classpath:
 * 1. Definition.md: Vai trò (Persona) & Rào chắn phạm vi (Strict Scope Guardrails), Chống Jailbreak.
 * 2. Context.md: Ngữ cảnh hệ thống, Hướng dẫn sử dụng app & Quy tắc nghiệp vụ chi tiết.
 * 3. Task.md: Nhiệm vụ trọng tâm & Nguyên tắc tư vấn gói tập từ Database.
 * 4. Format.md: Định dạng phản hồi, Kịch bản từ chối chuẩn (Refusal + Pivot).
 */
final class ChatbotScenario {

    private ChatbotScenario() {}

    static final String DEFINITION = loadPromptFile("chatbot/prompts/Definition.md");
    static final String CONTEXT = loadPromptFile("chatbot/prompts/Context.md");
    static final String TASK = loadPromptFile("chatbot/prompts/Task.md");
    static final String FORMAT = loadPromptFile("chatbot/prompts/Format.md");

    /**
     * Tổng hợp toàn bộ 4 khối prompt phục vụ System Instruction.
     */
    static final String RULES = String.join("\n\n",
            DEFINITION,
            TASK,
            FORMAT,
            CONTEXT
    );

    private static String loadPromptFile(String relativePath) {
        try (InputStream is = new ClassPathResource(relativePath).getInputStream()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            System.err.println("Warning: Không thể tải file prompt " + relativePath + ": " + e.getMessage());
            return "";
        }
    }
}
