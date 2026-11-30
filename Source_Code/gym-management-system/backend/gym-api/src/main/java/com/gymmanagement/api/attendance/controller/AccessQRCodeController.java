package com.gymmanagement.api.attendance.controller;

import com.gymmanagement.api.attendance.service.QRCodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/access-qr")
public class AccessQRCodeController {
    private final QRCodeService qrCodeService;

    public AccessQRCodeController(QRCodeService qrCodeService) {
        this.qrCodeService = qrCodeService;
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('MEMBER','TRAINER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Tạo mã QR ra vào cho hội viên hoặc huấn luyện viên")
    public QRCodeService.QRCodeResponse mine(Authentication authentication) {
        return qrCodeService.generateQRCode(UUID.fromString(authentication.getName()));
    }
}
