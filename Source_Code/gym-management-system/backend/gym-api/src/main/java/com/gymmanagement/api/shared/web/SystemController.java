package com.gymmanagement.api.shared.web;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SystemController {

    private static final List<String> MODULES = List.of(
            "auth", "member", "membership", "trainer", "booking", "notification");

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "application", "gym-api");
    }

    @GetMapping("/system/modules")
    public Map<String, Object> modules() {
        return Map.of("application", "gym-api", "architecture", "modular-monolith", "modules", MODULES);
    }
}
