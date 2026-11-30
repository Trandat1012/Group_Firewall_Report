package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import com.gymmanagement.api.auth.dto.ChangePasswordRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/staff/change-password")
public class StaffPasswordController {
    private final GymApiMemberClient client;
    public StaffPasswordController(GymApiMemberClient client) { this.client = client; }

    @GetMapping
    public String form(Model model) { model.addAttribute("passwordForm", new PasswordForm()); return "receptionists/change-password"; }

    @PostMapping
    public String change(@AuthenticationPrincipal GymApiPrincipal principal,
            @Valid @ModelAttribute("passwordForm") PasswordForm form, BindingResult errors,
            RedirectAttributes flash) {
        if (!errors.hasErrors() && !form.getNewPassword().equals(form.getConfirmPassword()))
            errors.rejectValue("confirmPassword", "password.mismatch", "Xác nhận mật khẩu không khớp");
        if (errors.hasErrors()) return "receptionists/change-password";
        try {
            client.changePassword(principal, new ChangePasswordRequest(null, form.getNewPassword(), form.getConfirmPassword()));
            flash.addFlashAttribute("successMessage", "Đã đổi mật khẩu thành công.");
            return "redirect:/staff";
        } catch (MemberClientException ex) {
            errors.reject("password.change", ex.getMessage()); return "receptionists/change-password";
        }
    }

    public static class PasswordForm {
        @NotBlank(message = "Vui lòng nhập mật khẩu mới")
        @Size(min = 8, max = 72, message = "Mật khẩu phải có từ 8 đến 72 ký tự")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
                message = "Mật khẩu phải có ít nhất một chữ và một số")
        private String newPassword;
        @NotBlank(message = "Vui lòng xác nhận mật khẩu mới")
        @Size(min = 8, max = 72, message = "Mật khẩu xác nhận phải có từ 8 đến 72 ký tự")
        private String confirmPassword;
        public String getNewPassword() { return newPassword; }
        public void setNewPassword(String value) { newPassword = value; }
        public String getConfirmPassword() { return confirmPassword; }
        public void setConfirmPassword(String value) { confirmPassword = value; }
    }
}
