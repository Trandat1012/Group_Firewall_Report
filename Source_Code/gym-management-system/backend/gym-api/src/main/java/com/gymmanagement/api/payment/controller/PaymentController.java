package com.gymmanagement.api.payment.controller;

import com.gymmanagement.api.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private static final MediaType HTML_UTF8 = MediaType.parseMediaType("text/html;charset=UTF-8");

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/vnpay/create-url")
    @PreAuthorize("hasRole('MEMBER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Tạo URL thanh toán VNPay")
    public ResponseEntity<Map<String, String>> createPaymentUrl(
            @RequestParam UUID packageId,
            Authentication authentication,
            HttpServletRequest request) {
        UUID accountId = UUID.fromString(authentication.getName());
        String url = paymentService.createPaymentUrl(packageId, accountId, request);
        return ResponseEntity.ok(Map.of("url", url));
    }

    @GetMapping("/vnpay/return")
    @Operation(summary = "Xử lý kết quả trả về từ VNPay")
    public ResponseEntity<String> vnpayReturn(@RequestParam Map<String, String> queryParams) {
        boolean success = paymentService.processReturn(queryParams);
        if (success) {
            return ResponseEntity.ok()
                    .contentType(HTML_UTF8)
                    .body(renderResultPage(true));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(HTML_UTF8)
                .body(renderResultPage(false));
    }

    private String renderResultPage(boolean success) {
        String accent = success ? "#16a66a" : "#dc3545";
        String soft = success ? "#e8f8f0" : "#fff0f1";
        String icon = success ? "✓" : "!";
        String eyebrow = success ? "GIAO DỊCH HOÀN TẤT" : "GIAO DỊCH CHƯA HOÀN TẤT";
        String title = success ? "Thanh toán thành công" : "Thanh toán không thành công";
        String description = success
                ? "Gói tập đã được kích hoạt. Thông tin đăng ký mới đã được cập nhật vào tài khoản của bạn."
                : "Giao dịch chưa được xác nhận hoặc thông tin phản hồi không hợp lệ. Tài khoản của bạn chưa bị tính phí bởi hệ thống.";
        String hint = success
                ? "Bạn có thể đóng trang này và quay lại ứng dụng PulseFit."
                : "Vui lòng quay lại ứng dụng và thực hiện thanh toán lại.";

        return """
                <!doctype html>
                <html lang="vi">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>%s - PulseFit</title>
                  <style>
                    *{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;padding:24px;
                    font-family:Inter,Segoe UI,Arial,sans-serif;color:#182033;background:linear-gradient(145deg,#f5f7ff 0%%,#edf3ff 55%%,#f7fbff 100%%)}
                    .card{width:min(100%%,540px);padding:42px 38px 34px;text-align:center;background:#fff;border:1px solid #e3e8f3;
                    border-radius:24px;box-shadow:0 24px 70px rgba(29,58,112,.14)}
                    .brand{display:inline-flex;align-items:center;gap:10px;margin-bottom:30px;color:#1265ed;font-size:21px;font-weight:900;letter-spacing:.02em}
                    .brand-mark{display:grid;place-items:center;width:42px;height:42px;border-radius:13px;background:#1768f7;color:#fff;font-size:23px}
                    .result-icon{display:grid;place-items:center;width:92px;height:92px;margin:0 auto 24px;border-radius:50%%;
                    background:%s;color:%s;font-size:52px;font-weight:800;box-shadow:0 12px 30px color-mix(in srgb,%s 22%%,transparent)}
                    .eyebrow{margin:0 0 10px;color:%s;font-size:12px;font-weight:850;letter-spacing:.13em}
                    h1{margin:0;font-size:clamp(27px,6vw,38px);line-height:1.15;letter-spacing:-.03em}
                    .description{margin:16px auto 0;max-width:430px;color:#626b80;font-size:16px;line-height:1.65}
                    .notice{margin:28px 0 22px;padding:15px 18px;border-radius:13px;background:#f6f8fc;color:#475166;font-size:14px;line-height:1.55}
                    button{width:100%%;min-height:52px;border:0;border-radius:13px;background:#1768f7;color:#fff;font-size:16px;font-weight:800;
                    cursor:pointer;box-shadow:0 10px 24px rgba(23,104,247,.28)}button:hover{background:#0f5bdb}
                    @media(max-width:560px){.card{padding:34px 22px 26px;border-radius:20px}.result-icon{width:80px;height:80px;font-size:44px}}
                  </style>
                </head>
                <body>
                  <main class="card">
                    <div class="brand"><span class="brand-mark">H</span><span>PULSEFIT</span></div>
                    <div class="result-icon">%s</div>
                    <p class="eyebrow">%s</p>
                    <h1>%s</h1>
                    <p class="description">%s</p>
                    <div class="notice">%s</div>
                    <button type="button" onclick="if(history.length>1){history.back()}else{window.close()}">Quay lại ứng dụng</button>
                  </main>
                </body>
                </html>
                """.formatted(title, soft, accent, accent, accent, icon, eyebrow, title, description, hint);
    }
}
