package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.receptionist.ReceptionistForm;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.AccountOperationResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/receptionists")
public class ReceptionistManagementController {
    private final GymApiMemberClient client;
    public ReceptionistManagementController(GymApiMemberClient client) { this.client = client; }

    @GetMapping
    public String list(@AuthenticationPrincipal GymApiPrincipal principal,
            @RequestParam(required = false) String query, @RequestParam(required = false) String accountStatus,
            @RequestParam(defaultValue = "0") int page, Model model) {
        shell(principal, model);
        model.addAttribute("query", query); model.addAttribute("accountStatus", accountStatus);
        try { model.addAttribute("result", client.findReceptionists(principal, query, accountStatus, null, Math.max(page, 0))); }
        catch (MemberClientException ex) { model.addAttribute("errorMessage", ex.getMessage()); }
        return "receptionists/list";
    }

    @GetMapping("/new")
    public String newForm(@AuthenticationPrincipal GymApiPrincipal principal, Model model) {
        model.addAttribute("receptionistForm", new ReceptionistForm());
        return form(principal, model, null);
    }

    @PostMapping
    public String create(@AuthenticationPrincipal GymApiPrincipal principal,
            @Valid @ModelAttribute("receptionistForm") ReceptionistForm value, BindingResult errors,
            Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) return form(principal, model, null);
        try {
            var response = client.createReceptionist(principal, value.toPayload());
            operationMessage(flash, response);
            return "redirect:/admin/receptionists/" + response.receptionist().id();
        } catch (MemberClientException ex) {
            errors.reject("receptionist.create", ex.getMessage());
            return form(principal, model, null);
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable String id, @AuthenticationPrincipal GymApiPrincipal principal,
            Model model, RedirectAttributes flash) {
        try {
            shell(principal, model); model.addAttribute("receptionist", client.findReceptionist(principal, id));
            return "receptionists/detail";
        } catch (MemberClientException ex) {
            flash.addFlashAttribute("errorMessage", ex.getMessage()); return "redirect:/admin/receptionists";
        }
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable String id, @AuthenticationPrincipal GymApiPrincipal principal,
            Model model, RedirectAttributes flash) {
        try {
            model.addAttribute("receptionistForm", ReceptionistForm.from(client.findReceptionist(principal, id)));
            return form(principal, model, id);
        } catch (MemberClientException ex) {
            flash.addFlashAttribute("errorMessage", ex.getMessage()); return "redirect:/admin/receptionists";
        }
    }

    @PostMapping("/{id}")
    public String update(@PathVariable String id, @AuthenticationPrincipal GymApiPrincipal principal,
            @Valid @ModelAttribute("receptionistForm") ReceptionistForm value, BindingResult errors,
            Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) return form(principal, model, id);
        try {
            client.updateReceptionist(principal, id, value.toPayload());
            flash.addFlashAttribute("successMessage", "Đã cập nhật hồ sơ lễ tân.");
            return "redirect:/admin/receptionists/" + id;
        } catch (MemberClientException ex) {
            errors.reject("receptionist.update", ex.getMessage()); return form(principal, model, id);
        }
    }

    @PostMapping("/{id}/active-status")
    public String status(@PathVariable String id, @RequestParam boolean active,
            @AuthenticationPrincipal GymApiPrincipal principal, RedirectAttributes flash) {
        try {
            client.updateReceptionistStatus(principal, id, active);
            flash.addFlashAttribute("successMessage", active ? "Đã kích hoạt tài khoản lễ tân." : "Đã ngừng hoạt động tài khoản lễ tân.");
        } catch (MemberClientException ex) { flash.addFlashAttribute("errorMessage", ex.getMessage()); }
        return "redirect:/admin/receptionists/" + id;
    }

    @PostMapping("/{id}/reset-password")
    public String reset(@PathVariable String id, @AuthenticationPrincipal GymApiPrincipal principal, RedirectAttributes flash) {
        try { operationMessage(flash, client.resetReceptionistPassword(principal, id)); }
        catch (MemberClientException ex) { flash.addFlashAttribute("errorMessage", ex.getMessage()); }
        return "redirect:/admin/receptionists/" + id;
    }

    private void operationMessage(RedirectAttributes flash, AccountOperationResponse response) {
        flash.addFlashAttribute(response.emailSent() ? "successMessage" : "warningMessage", response.message());
    }

    private String form(GymApiPrincipal principal, Model model, String id) {
        shell(principal, model);
        model.addAttribute("isEditing", id != null);
        model.addAttribute("formTitle", id == null ? "Thêm lễ tân" : "Chỉnh sửa lễ tân");
        model.addAttribute("formAction", "/admin/receptionists" + (id == null ? "" : "/" + id));
        model.addAttribute("backUrl", "/admin/receptionists" + (id == null ? "" : "/" + id));
        return "receptionists/form";
    }

    private void shell(GymApiPrincipal principal, Model model) {
        model.addAttribute("portal", "admin"); model.addAttribute("basePath", "/admin"); model.addAttribute("isAdmin", true);
        model.addAttribute("phone", principal.phone()); model.addAttribute("fullName", principal.fullName());
        model.addAttribute("roleName", "Quản trị viên");
    }
}
