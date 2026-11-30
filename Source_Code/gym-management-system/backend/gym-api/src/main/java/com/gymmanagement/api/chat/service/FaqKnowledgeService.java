package com.gymmanagement.api.chat.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/** Keyword retrieval over the approved FAQ, used before any external LLM call. */
@Service
public class FaqKnowledgeService {
    private final ObjectMapper objectMapper;
    private List<FaqEntry> entries = List.of();

    public FaqKnowledgeService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    void load() {
        try (InputStream input = new ClassPathResource("chatbot/faq.json").getInputStream()) {
            entries = objectMapper.readValue(input, new TypeReference<FaqDocument>() {}).entries();
        } catch (Exception exception) {
            throw new IllegalStateException("Không thể tải chatbot/faq.json", exception);
        }
    }

    public Optional<String> findAnswer(String question) {
        Set<String> queryTokens = tokens(question);
        if (queryTokens.isEmpty()) return Optional.empty();

        FaqEntry best = null;
        double bestScore = 0;
        String normalizedQuestion = normalize(question);
        for (FaqEntry entry : entries) {
            for (String example : entry.examples()) {
                Set<String> exampleTokens = tokens(example);
                long overlap = exampleTokens.stream().filter(queryTokens::contains).count();
                double score = overlap / (double) Math.max(1, exampleTokens.size());
                if (normalizedQuestion.contains(normalize(example))) score += 1;
                if (score > bestScore) {
                    bestScore = score;
                    best = entry;
                }
            }
        }
        // A single generic word (for example "gói") must not accidentally match an FAQ.
        return best != null && bestScore >= 0.5 ? Optional.of(best.answer()) : Optional.empty();
    }

    private Set<String> tokens(String value) {
        return Arrays.stream(normalize(value).split("\\s+"))
                .filter(token -> !token.isBlank())
                .collect(Collectors.toSet());
    }

    private String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private record FaqDocument(int version, List<FaqEntry> entries) {}
    private record FaqEntry(String id, String title, List<String> examples, String answer) {}
}
