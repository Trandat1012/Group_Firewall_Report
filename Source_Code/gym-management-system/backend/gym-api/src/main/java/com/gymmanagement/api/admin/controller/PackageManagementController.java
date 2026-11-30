package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.GymApiMemberClient.PackagePayload;
import com.gymmanagement.api.admin.member.GymApiMemberClient.PackageStatusPayload;
import com.gymmanagement.api.admin.member.GymApiMemberClient.PackageView;
import com.gymmanagement.api.admin.member.GymApiMemberClient.CreateSubscriptionPayload;
import com.gymmanagement.api.admin.member.GymApiMemberClient.MemberView;
import java.time.LocalDate;
import java.util.List;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/{portal:admin|staff}/packages")
public class PackageManagementController {
    private static final Map<String, String> PACKAGE_STATUS_LABELS = Map.of(
            "ACTIVE", "Đang kinh doanh",
            "INACTIVE", "Ngừng kinh doanh");

    private final GymApiMemberClient memberClient;

    public PackageManagementController(GymApiMemberClient memberClient) {
        this.memberClient = memberClient;
    }

    @GetMapping
    public String list(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {
        addShell(model, portal, principal);
        try {
            model.addAttribute("packages", memberClient.findPackages(principal));
            if (!"admin".equals(portal)) {
                model.addAttribute("today", LocalDate.now());
            }
        } catch (MemberClientException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
        }
        return "packages/list";
    }

    @GetMapping("/member-search")
    @PreAuthorize("hasRole('RECEPTIONIST')")
    @ResponseBody
    public List<MemberView> searchMemberByPhone(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            @RequestParam String phone) {
        String keyword = phone == null ? "" : phone.replaceAll("\\s+", "").trim();
        if ("admin".equals(portal) || keyword.length() < 3) {
            return List.of();
        }
        return memberClient.findByPhone(principal, keyword);
    }

    @PostMapping("/register")
    @PreAuthorize("hasRole('RECEPTIONIST')")
    public String registerForMember(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            @RequestParam String memberId,
            @RequestParam String packageId,
            @RequestParam LocalDate startDate,
            RedirectAttributes redirectAttributes) {
        if ("admin".equals(portal)) {
            redirectAttributes.addFlashAttribute("errorMessage", "Chức năng đăng ký trực tiếp dành cho lễ tân.");
            return "redirect:/admin/packages";
        }
        try {
            memberClient.createSubscription(principal, memberId, new CreateSubscriptionPayload(packageId, startDate));
            redirectAttributes.addFlashAttribute("successMessage", "Đã đăng ký hoặc gia hạn gói tập cho hội viên.");
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/staff/packages";
    }

    @GetMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    public String createForm(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {
        addShell(model, portal, principal);
        if (!model.containsAttribute("packagePayload")) {
            model.addAttribute("packagePayload", new PackagePayload("", "", "", null, null, null));
        }
        model.addAttribute("editing", false);
        model.addAttribute("formAction", "/" + portal + "/packages/create");
        return "packages/form";
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    public String create(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            @ModelAttribute("packagePayload") PackagePayload payload,
            RedirectAttributes redirectAttributes) {
        try {
            memberClient.createPackage(principal, payload);
            redirectAttributes.addFlashAttribute("successMessage", "Tạo gói tập thành công!");
            return "redirect:/" + portal + "/packages";
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            redirectAttributes.addFlashAttribute("packagePayload", payload);
            return "redirect:/" + portal + "/packages/create";
        }
    }

    @GetMapping("/{packageId}")
    public String detail(
            @PathVariable String portal,
            @PathVariable String packageId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {
        addShell(model, portal, principal);
        try {
            model.addAttribute("packageItem", memberClient.findPackage(principal, packageId));
        } catch (MemberClientException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
        }
        return "packages/detail";
    }

    @GetMapping("/{packageId}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String editForm(
            @PathVariable String portal,
            @PathVariable String packageId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {
        addShell(model, portal, principal);
        try {
            PackageView item = memberClient.findPackage(principal, packageId);
            if (!model.containsAttribute("packagePayload")) {
                model.addAttribute("packagePayload", new PackagePayload(
                        item.packageCode(), item.name(), item.description(), item.durationDays(),
                        item.price(), item.ptSessionsIncluded()));
            }
            model.addAttribute("packageId", packageId);
            model.addAttribute("editing", true);
            model.addAttribute("formAction", "/" + portal + "/packages/" + packageId + "/edit");
            return "packages/form";
        } catch (MemberClientException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
            return "packages/detail";
        }
    }

    @PostMapping("/{packageId}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(
            @PathVariable String portal,
            @PathVariable String packageId,
            @AuthenticationPrincipal GymApiPrincipal principal,
            @ModelAttribute("packagePayload") PackagePayload payload,
            RedirectAttributes redirectAttributes) {
        try {
            memberClient.updatePackage(principal, packageId, payload);
            redirectAttributes.addFlashAttribute("successMessage", "Cập nhật gói tập thành công!");
            return "redirect:/" + portal + "/packages/" + packageId;
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            redirectAttributes.addFlashAttribute("packagePayload", payload);
            return "redirect:/" + portal + "/packages/" + packageId + "/edit";
        }
    }

    @PostMapping("/{packageId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public String updateStatus(
            @PathVariable String portal,
            @PathVariable String packageId,
            @RequestParam String status,
            @AuthenticationPrincipal GymApiPrincipal principal,
            RedirectAttributes redirectAttributes) {
        try {
            memberClient.updatePackageStatus(principal, packageId, new PackageStatusPayload(status));
            String message = "INACTIVE".equals(status)
                    ? "Đã tạm ngưng kinh doanh gói tập."
                    : "Đã mở bán lại gói tập.";
            redirectAttributes.addFlashAttribute("successMessage", message);
        } catch (MemberClientException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/" + portal + "/packages/" + packageId;
    }

    private void addShell(Model model, String portal, GymApiPrincipal principal) {
        model.addAttribute("portal", portal);
        model.addAttribute("basePath", "/" + portal);
        model.addAttribute("isAdmin", "ADMIN".equals(principal.role()));
        model.addAttribute("roleName", "ADMIN".equals(principal.role()) ? "Quản trị viên" : "Nhân viên lễ tân");
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
        model.addAttribute("packageStatusLabels", PACKAGE_STATUS_LABELS);
    }
}
