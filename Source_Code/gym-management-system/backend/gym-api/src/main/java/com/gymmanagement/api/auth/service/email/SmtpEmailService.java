package com.gymmanagement.api.auth.service.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "mail.delivery", havingValue = "smtp")
public class SmtpEmailService implements EmailService {
    private final JavaMailSender mailSender;
    private final String sender;

    @Override
    public void sendReceptionistTemporaryPassword(String email, String fullName, String phone, String temporaryPassword) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(sender);
            helper.setTo(email);
            helper.setSubject("Mật khẩu tạm tài khoản lễ tân PulseFit");
            helper.setText("""
                    Xin chào %s,

                    Tài khoản lễ tân PulseFit của bạn đã được cấp mật khẩu tạm.
                    Số điện thoại đăng nhập: %s
                    Mật khẩu tạm thời: %s

                    Vui lòng đăng nhập tại trang /login và đổi mật khẩu trước khi sử dụng hệ thống.
                    Nếu bạn không yêu cầu thay đổi này, hãy liên hệ quản trị viên.
                    """.formatted(fullName, phone, temporaryPassword), false);
            mailSender.send(message);
        } catch (MessagingException exception) {
            throw new IllegalStateException("Không thể gửi email mật khẩu lễ tân.", exception);
        }
    }

    public SmtpEmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username}") String sender) {
        this.mailSender = mailSender;
        this.sender = sender;
    }

    @Override
    public void sendTemporaryPassword(
            String email, String fullName, String phone, String temporaryPassword) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(sender);
            helper.setTo(email);
            helper.setSubject("Tài khoản hội viên PulseFit");
            helper.setText("""
                    Xin chào %s,

                    Hồ sơ hội viên PulseFit của bạn đã được tạo thành công.
                    Số điện thoại đăng nhập: %s
                    Mật khẩu tạm thời: %s

                    Vui lòng đăng nhập và đổi mật khẩu ngay trong lần sử dụng đầu tiên.
                    """.formatted(fullName, phone, temporaryPassword), false);
            mailSender.send(message);
        } catch (MessagingException exception) {
            throw new IllegalStateException("Không thể gửi email mật khẩu khởi tạo.", exception);
        }
    }

    @Override
    public void sendTrainerTemporaryPassword(
            String email, String fullName, String phone, String temporaryPassword) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(sender);
            helper.setTo(email);
            helper.setSubject("Tài khoản huấn luyện viên PulseFit");
            helper.setText("""
                    Xin chào %s,

                    Tài khoản huấn luyện viên PulseFit của bạn đã được tạo thành công.
                    Số điện thoại đăng nhập: %s
                    Mật khẩu tạm thời: %s

                    Vui lòng đăng nhập và đổi mật khẩu ngay trong lần sử dụng đầu tiên.
                    """.formatted(fullName, phone, temporaryPassword), false);
            mailSender.send(message);
        } catch (MessagingException exception) {
            throw new IllegalStateException("Không thể gửi email mật khẩu khởi tạo.", exception);
        }
    }

    @Override
    public void sendPasswordReset(String email, String fullName, String phone, String temporaryPassword) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(sender);
            helper.setTo(email);
            helper.setSubject("Cấp lại mật khẩu PulseFit");
            helper.setText("""
                    Xin chào %s,

                    PulseFit đã cấp một mật khẩu tạm mới cho tài khoản của bạn.
                    Số điện thoại đăng nhập: %s
                    Mật khẩu tạm thời: %s

                    Vui lòng đăng nhập bằng mật khẩu này và đổi mật khẩu ngay sau khi đăng nhập.
                    Nếu bạn không thực hiện yêu cầu này, hãy liên hệ quản trị viên.
                    """.formatted(fullName, phone, temporaryPassword), false);
            mailSender.send(message);
        } catch (MessagingException exception) {
            throw new IllegalStateException("Không thể gửi email cấp lại mật khẩu.", exception);
        }
    }
}
