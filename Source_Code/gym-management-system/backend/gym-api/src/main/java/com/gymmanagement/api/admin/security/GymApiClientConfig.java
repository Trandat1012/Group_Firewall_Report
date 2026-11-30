package com.gymmanagement.api.admin.security;

import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình Admin Portal. Toàn bộ giao tiếp của module Admin đã chuyển sang
 * gọi trực tiếp Application Service nội bộ (In-Process) theo chuẩn Modular Monolith,
 * không còn khởi tạo RestClient tự gọi loopback HTTP.
 */
@Configuration
public class GymApiClientConfig {
}
