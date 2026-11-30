package com.gymmanagement.api.chat.config;

import com.google.genai.Client;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình Google Gen AI Java SDK Client.
 * <p>
 * Theo tài liệu chính thức tại <a href="https://ai.google.dev/gemini-api/docs">ai.google.dev</a>,
 * Client là entry-point duy nhất để gọi model Gemini.
 */
@Configuration
public class GeminiConfig {

    @Value("${gemini.api.key:}")
    private String apiKey;

    @Value("${gemini.api.model:gemini-2.5-flash}")
    private String modelName;

    @Bean
    public Client googleGenAiClient() {
        try {
            if (apiKey != null && !apiKey.isBlank()) {
                return Client.builder().apiKey(apiKey).build();
            }
            // SDK tự đọc từ biến môi trường GOOGLE_API_KEY hoặc GEMINI_API_KEY
            return new Client();
        } catch (Exception e) {
            System.err.println("Warning: Google Gen AI Client could not be initialized (No API Key found). Fallback mode will be used: " + e.getMessage());
            return null;
        }
    }

    @Bean
    public String geminiModelName() {
        return modelName;
    }
}
