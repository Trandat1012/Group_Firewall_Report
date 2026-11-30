package com.gymmanagement.api.attendance.controller;

import com.gymmanagement.api.attendance.service.QRCodeService;
import com.gymmanagement.api.attendance.service.QRCodeService.CheckInResult;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/turnstile")
public class TurnstileController {

    private final QRCodeService qrCodeService;

    public TurnstileController(QRCodeService qrCodeService) {
        this.qrCodeService = qrCodeService;
    }

    @PostMapping("/scan")
    @Operation(summary = "Lễ tân xác thực mã QR ra vào")
    public ResponseEntity<CheckInResult> scanQRCode(@RequestBody Map<String, String> payload) {
        String tokenHash = payload.get("token");
        String gate = payload.get("gate");
        if (tokenHash == null || tokenHash.isBlank()) {
            return ResponseEntity.badRequest().body(
                    CheckInResult.denied("Token không hợp lệ", null, null));
        }

        try {
            CheckInResult result = qrCodeService.processTurnstileCheckIn(tokenHash, gate);
            return ResponseEntity.ok(result);
        } catch (IllegalStateException | ResourceNotFoundException e) {
            return ResponseEntity.badRequest().body(
                    CheckInResult.denied(e.getMessage(), null, null));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(
                    CheckInResult.denied("Không thể xác thực mã QR", null, null));
        }
    }
}
