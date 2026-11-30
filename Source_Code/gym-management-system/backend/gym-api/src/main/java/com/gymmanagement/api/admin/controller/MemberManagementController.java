package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.AvatarStorage;
import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.member.MemberForm;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/{portal:admin|staff}/members")
public class MemberManagementController {
    private static final Map<String, String> ACCOUNT_STATUS_LABELS = Map.of(
            "ACTIVE", "Đang hoạt động",
            "LOCKED", "Đã khóa");
    private static final Map<String, String> MEMBERSHIP_STATUS_LABELS = Map.of(
            "NO_PACKAGE", "Chưa có gói",
            "ACTIVE", "Đang sử dụng",
            "EXPIRING_SOON", "Sắp hết hạn",
            "EXPIRED", "Đã hết hạn");
    private static final Map<String, String> SUBSCRIPTION_STATUS_LABELS = Map.of(
            "PENDING", "Chờ thanh toán",
            "SCHEDULED", "Chờ kích hoạt",
            "ACTIVE", "Đang sử dụng",
            "ON_HOLD", "Đang bảo lưu",
            "EXPIRED", "Đã hết hạn",
            "CANCELLED", "Đã hủy");

    private final GymApiMemberClient memberClient;
    private final AvatarStorage avatarStorage;

    public MemberManagementController(GymApiMemberClient memberClient, AvatarStorage avatarStorage) {
        this.memberClient = memberClient;
        this.avatarStorage = avatarStorage;
    }

    @GetMapping
    public String list(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String accountStatus,
            @RequestParam(required = false) String membershipStatus,
            @RequestParam(defaultValue = "0") int page,
            Model model) {
        addShell(model, portal, principal);
        model.addAttribute("query", query);
        model.addAttribute("accountStatus", accountStatus);
        model.addAttribute("membershipStatus", membershipStatus);
        try {
            model.addAttribute("memberPage", memberClient.findAll(
                    principal, query, accountStatus, membershipStatus, page));
        } catch (MemberClientException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
        }
        return "members/list";
    }

    @GetMapping("/new")
    public String createForm(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {
        addShell(model, portal, principal);
        model.addAttribute("memberForm", new MemberForm());
        model.addAttribute("formTitle", "Thêm hội viên");
        model.addAttribute("formAction", "/" + portal + "/members");
        return "members/form";
    }

    @PostMapping
    public String create(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            @Valid @ModelAttribute("memberForm") MemberForm form,
            BindingResult bindingResult,
            @RequestParam(name = "avatar", required = false) MultipartFile avatar,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return showInvalidForm(model, portal, principal, "Thêm hội viên", "/" + portal + "/members");
        }
        try {
            String avatarUrl = avatarStorage.save(avatar, null);
            memberClient.create(principal, form.toPayload(avatarUrl));
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Đã tạo hồ sơ và gửi mật khẩu khởi tạo qua email.");
            return "redirect:/" + portal + "/members";
        } catch (IllegalArgumentException | IllegalStateException | MemberClientException exception) {
            bindingResult.reject("member.create", exception.getMessage());
            return showInvalidForm(model, portal, principal, "Thêm hội viên", "/" + portal + "/members");
        }
    }

    @GetMapping("/{memberId}")
    public String detail(
            @PathVariable String portal,
            @PathVariable String memberId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            addShell(model, portal, principal);
            var member = memberClient.findById(principal, memberId);
            model.addAttribute("member", member);
            String membershipLabel = MEMBERSHIP_STATUS_LABELS.getOrDefault(
                    member.membershipStatus(), "Chưa có gói");
            try {
                var subscriptions = memberClient.findSubscriptions(principal, memberId);
                model.addAttribute("subscriptions", subscriptions);
                model.addAttribute("subscriptionStatusLabels", SUBSCRIPTION_STATUS_LABELS);
                if (subscriptions.stream().anyMatch(item -> "ACTIVE".equals(item.status()))) {
                    membershipLabel = "Đang sử dụng";
                } else if (subscriptions.stream().anyMatch(item -> "ON_HOLD".equals(item.status()))) {
                    membershipLabel = "Đang bảo lưu";
                } else if (!subscriptions.isEmpty()) {
                    membershipLabel = "Đã hết hạn";
                }
            } catch (MemberClientException ignored) {}
            model.addAttribute("displayMembershipStatus", membershipLabel);
            try { model.addAttribute("packages", memberClient.findPackages(principal)); } catch (MemberClientException ignored) {}
            try { model.addAttribute("checkIns", memberClient.findCheckIns(principal, memberId)); } catch (MemberClientException ignored) {}
            try { model.addAttribute("measurements", memberClient.findMeasurements(principal, memberId)); } catch (MemberClientException ignored) {}
            return "members/detail";
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            return "redirect:/" + portal + "/members";
        }
    }

    @PostMapping("/{memberId}/subscriptions")
    public String addSubscription(
            @PathVariable String portal,
            @PathVariable String memberId,
            @RequestParam String packageId,
            @RequestParam(required = false) String startDate,
            @AuthenticationPrincipal GymApiPrincipal principal,
            RedirectAttributes redirectAttributes) {
        try {
            java.time.LocalDate parsedStartDate = (startDate != null && !startDate.isBlank())
                    ? java.time.LocalDate.parse(startDate)
                    : null;
            memberClient.createSubscription(principal, memberId,
                    new GymApiMemberClient.CreateSubscriptionPayload(packageId, parsedStartDate));
            redirectAttributes.addFlashAttribute("successMessage", "Đã đăng ký hoặc gia hạn gói tập cho hội viên.");
        } catch (Exception exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/" + portal + "/members/" + memberId;
    }

    @GetMapping("/{memberId}/edit")
    public String editForm(
            @PathVariable String portal,
            @PathVariable String memberId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            var member = memberClient.findById(principal, memberId);
            addShell(model, portal, principal);
            model.addAttribute("member", member);
            model.addAttribute("memberForm", MemberForm.from(member));
            model.addAttribute("formTitle", "Chỉnh sửa hội viên");
            model.addAttribute("formAction", "/" + portal + "/members/" + memberId);
            return "members/form";
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            return "redirect:/" + portal + "/members";
        }
    }

    @PostMapping("/{memberId}")
    public String update(
            @PathVariable String portal,
            @PathVariable String memberId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            @Valid @ModelAttribute("memberForm") MemberForm form,
            BindingResult bindingResult,
            @RequestParam(name = "avatar", required = false) MultipartFile avatar,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return showEditInvalidForm(model, portal, principal, memberId, form);
        }
        try {
            String avatarUrl = avatarStorage.save(avatar, form.getAvatarUrl());
            memberClient.update(principal, memberId, form.toPayload(avatarUrl));
            redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật hồ sơ hội viên.");
            return "redirect:/" + portal + "/members/" + memberId;
        } catch (IllegalArgumentException | IllegalStateException | MemberClientException exception) {
            bindingResult.reject("member.update", exception.getMessage());
            return showEditInvalidForm(model, portal, principal, memberId, form);
        }
    }

    @PostMapping("/{memberId}/active-status")
    public String updateActiveStatus(
            @PathVariable String portal,
            @PathVariable String memberId,
            @RequestParam boolean active,
            @AuthenticationPrincipal GymApiPrincipal principal,
            RedirectAttributes redirectAttributes) {
        try {
            memberClient.updateActiveStatus(principal, memberId, active);
            redirectAttributes.addFlashAttribute("successMessage",
                    active ? "Đã kích hoạt tài khoản hội viên." : "Đã ngừng hoạt động tài khoản hội viên.");
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/" + portal + "/members/" + memberId;
    }

    @PostMapping("/{memberId}/lock-status")
    @PreAuthorize("hasRole('ADMIN')")
    public String updateLockedStatus(
            @PathVariable String portal,
            @PathVariable String memberId,
            @RequestParam boolean locked,
            @AuthenticationPrincipal GymApiPrincipal principal,
            RedirectAttributes redirectAttributes) {
        try {
            memberClient.updateLockedStatus(principal, memberId, locked);
            redirectAttributes.addFlashAttribute("successMessage",
                    locked ? "Đã khóa tài khoản hội viên." : "Đã mở khóa tài khoản hội viên.");
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/" + portal + "/members/" + memberId;
    }

    @PostMapping("/{memberId}/hold/end-early")
    public String endHoldEarly(
            @PathVariable String portal,
            @PathVariable String memberId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            RedirectAttributes redirectAttributes) {
        try {
            memberClient.endHoldEarly(principal, memberId);
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Đã kết thúc bảo lưu sớm và kích hoạt lại gói tập.");
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/" + portal + "/members/" + memberId;
    }

    private String showInvalidForm(
            Model model, String portal, GymApiPrincipal principal, String title, String action) {
        addShell(model, portal, principal);
        model.addAttribute("formTitle", title);
        model.addAttribute("formAction", action);
        return "members/form";
    }

    private String showEditInvalidForm(
            Model model, String portal, GymApiPrincipal principal, String memberId, MemberForm form) {
        addShell(model, portal, principal);
        model.addAttribute("member", Map.of("id", memberId, "avatarUrl",
                form.getAvatarUrl() == null ? "" : form.getAvatarUrl()));
        model.addAttribute("formTitle", "Chỉnh sửa hội viên");
        model.addAttribute("formAction", "/" + portal + "/members/" + memberId);
        return "members/form";
    }

    private void addShell(Model model, String portal, GymApiPrincipal principal) {
        model.addAttribute("portal", portal);
        model.addAttribute("basePath", "/" + portal);
        model.addAttribute("isAdmin", "ADMIN".equals(principal.role()));
        model.addAttribute("roleName", "ADMIN".equals(principal.role()) ? "Quản trị viên" : "Nhân viên lễ tân");
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
        model.addAttribute("accountStatusLabels", ACCOUNT_STATUS_LABELS);
        model.addAttribute("membershipStatusLabels", MEMBERSHIP_STATUS_LABELS);
    }
}
