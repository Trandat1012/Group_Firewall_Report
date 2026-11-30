package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.AvatarStorage;
import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import com.gymmanagement.api.admin.trainer.TrainerForm;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/trainers")
public class TrainerManagementController {
    private final GymApiMemberClient client;
    private final AvatarStorage avatarStorage;

    public TrainerManagementController(GymApiMemberClient client, AvatarStorage avatarStorage) {
        this.client = client;
        this.avatarStorage = avatarStorage;
    }

    @GetMapping
    public String list(@AuthenticationPrincipal GymApiPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String accountStatus,
            Model model) {
        addShell(model, principal);
        model.addAttribute("query", query);
        model.addAttribute("accountStatus", accountStatus);
        try {
            String keyword = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            var trainers = client.findTrainers(principal).stream()
                    .filter(trainer -> keyword.isEmpty()
                            || contains(trainer.fullName(), keyword)
                            || contains(trainer.phone(), keyword)
                            || contains(trainer.email(), keyword)
                            || contains(trainer.specialization(), keyword))
                    .filter(trainer -> accountStatus == null || accountStatus.isBlank()
                            || ("ACTIVE".equals(accountStatus) && trainer.active())
                            || ("INACTIVE".equals(accountStatus) && !trainer.active()))
                    .toList();
            model.addAttribute("trainers", trainers);
        } catch (MemberClientException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
        }
        return "trainers/list";
    }

    @GetMapping("/{trainerId}")
    public String detail(@PathVariable String trainerId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model, RedirectAttributes redirectAttributes) {
        try {
            addShell(model, principal);
            model.addAttribute("trainer", client.findTrainer(principal, trainerId));
            return "trainers/detail";
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            return "redirect:/admin/trainers";
        }
    }

    @GetMapping("/new")
    public String createForm(@AuthenticationPrincipal GymApiPrincipal principal, Model model) {
        addShell(model, principal);
        model.addAttribute("trainerForm", new TrainerForm());
        model.addAttribute("formTitle", "Thêm huấn luyện viên");
        model.addAttribute("formAction", "/admin/trainers");
        model.addAttribute("backUrl", "/admin/trainers");
        model.addAttribute("isEditing", false);
        return "trainers/form";
    }

    @PostMapping
    public String create(@AuthenticationPrincipal GymApiPrincipal principal,
            @Valid @ModelAttribute("trainerForm") TrainerForm form,
            BindingResult bindingResult,
            @RequestParam(name = "avatar", required = false) MultipartFile avatar,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return showInvalidCreateForm(principal, model);
        }
        try {
            String avatarUrl = avatarStorage.save(avatar, form.getAvatarUrl());
            client.createTrainer(principal, form.toPayload(avatarUrl));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã tạo tài khoản PT và gửi mật khẩu tạm qua email.");
            return "redirect:/admin/trainers";
        } catch (IllegalArgumentException | IllegalStateException | MemberClientException exception) {
            bindingResult.reject("trainer.create", exception.getMessage());
            return showInvalidCreateForm(principal, model);
        }
    }

    private String showInvalidCreateForm(GymApiPrincipal principal, Model model) {
        addShell(model, principal);
        model.addAttribute("formTitle", "Thêm huấn luyện viên");
        model.addAttribute("formAction", "/admin/trainers");
        model.addAttribute("backUrl", "/admin/trainers");
        model.addAttribute("isEditing", false);
        return "trainers/form";
    }

    @GetMapping("/{trainerId}/edit")
    public String editForm(@PathVariable String trainerId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model, RedirectAttributes redirectAttributes) {
        try {
            var trainer = client.findTrainer(principal, trainerId);
            addShell(model, principal);
            model.addAttribute("trainer", trainer);
            model.addAttribute("trainerForm", TrainerForm.from(trainer));
            model.addAttribute("formTitle", "Chỉnh sửa huấn luyện viên");
            model.addAttribute("formAction", "/admin/trainers/" + trainerId);
            model.addAttribute("backUrl", "/admin/trainers/" + trainerId);
            model.addAttribute("isEditing", true);
            return "trainers/form";
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            return "redirect:/admin/trainers";
        }
    }

    @PostMapping("/{trainerId}")
    public String update(@PathVariable String trainerId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            @Valid @ModelAttribute("trainerForm") TrainerForm form,
            BindingResult bindingResult,
            @RequestParam(name = "avatar", required = false) MultipartFile avatar,
            Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return showInvalidEditForm(trainerId, form, principal, model);
        }
        try {
            String avatarUrl = avatarStorage.save(avatar, form.getAvatarUrl());
            client.updateTrainer(principal, trainerId, form.toPayload(avatarUrl));
            redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật thông tin huấn luyện viên.");
            return "redirect:/admin/trainers/" + trainerId;
        } catch (IllegalArgumentException | IllegalStateException | MemberClientException exception) {
            bindingResult.reject("trainer.update", exception.getMessage());
            return showInvalidEditForm(trainerId, form, principal, model);
        }
    }

    @PostMapping("/{trainerId}/active-status")
    public String updateActiveStatus(@PathVariable String trainerId,
            @RequestParam boolean active,
            @AuthenticationPrincipal GymApiPrincipal principal,
            RedirectAttributes redirectAttributes) {
        try {
            client.updateTrainerActiveStatus(principal, trainerId, active);
            redirectAttributes.addFlashAttribute("successMessage",
                    active ? "Đã kích hoạt tài khoản PT." : "Đã ngừng hoạt động tài khoản PT.");
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/admin/trainers/" + trainerId;
    }

    private String showInvalidEditForm(String trainerId, TrainerForm form,
            GymApiPrincipal principal, Model model) {
        addShell(model, principal);
        model.addAttribute("trainer", java.util.Map.of("id", trainerId));
        model.addAttribute("formTitle", "Chỉnh sửa huấn luyện viên");
        model.addAttribute("formAction", "/admin/trainers/" + trainerId);
        model.addAttribute("backUrl", "/admin/trainers/" + trainerId);
        model.addAttribute("isEditing", true);
        return "trainers/form";
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword);
    }

    private void addShell(Model model, GymApiPrincipal principal) {
        model.addAttribute("portal", "admin");
        model.addAttribute("basePath", "/admin");
        model.addAttribute("isAdmin", true);
        model.addAttribute("roleName", "Quản trị viên");
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
    }
}
