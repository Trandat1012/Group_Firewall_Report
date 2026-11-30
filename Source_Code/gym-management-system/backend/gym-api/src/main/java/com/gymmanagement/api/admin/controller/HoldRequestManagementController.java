package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.security.GymApiPrincipal;
import com.gymmanagement.api.membership.dto.HoldRequestResponse;
import com.gymmanagement.api.membership.dto.RejectHoldRequestRequest;
import com.gymmanagement.api.membership.entity.HoldRequestStatus;
import com.gymmanagement.api.membership.service.AdminHoldRequestService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/{portal:admin|staff}/hold-requests")
@PreAuthorize("hasRole('ADMIN')")
public class HoldRequestManagementController {

    private final AdminHoldRequestService service;

    public HoldRequestManagementController(AdminHoldRequestService service) {
        this.service = service;
    }

    @GetMapping
    public String list(@PathVariable String portal,
                       @AuthenticationPrincipal GymApiPrincipal principal,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) HoldRequestStatus status,
                       Model model) {
        addShell(model, portal, principal);
        
        Pageable pageable = PageRequest.of(page, 10, Sort.by("submittedAt").descending());
        Page<HoldRequestResponse> requestPage = service.getRequests(status, pageable);
        
        model.addAttribute("requestPage", requestPage);
        model.addAttribute("selectedStatus", status == null ? "ALL" : status.name());
        return "hold-requests/list";
    }

    @PostMapping("/{id}/approve")
    public String approve(@PathVariable String portal,
                          @PathVariable UUID id,
                          @AuthenticationPrincipal GymApiPrincipal principal,
                          RedirectAttributes redirectAttributes) {
        try {
            service.approveRequest(id, UUID.fromString(principal.id()));
            redirectAttributes.addFlashAttribute("successMessage", "Đã duyệt yêu cầu bảo lưu thành công.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/" + portal + "/hold-requests";
    }

    @PostMapping("/{id}/reject")
    public String reject(@PathVariable String portal,
                         @PathVariable UUID id,
                         @RequestParam String rejectReason,
                         @AuthenticationPrincipal GymApiPrincipal principal,
                         RedirectAttributes redirectAttributes) {
        try {
            service.rejectRequest(id, new RejectHoldRequestRequest(rejectReason), UUID.fromString(principal.id()));
            redirectAttributes.addFlashAttribute("successMessage", "Đã từ chối yêu cầu bảo lưu thành công.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/" + portal + "/hold-requests";
    }

    private void addShell(Model model, String portal, GymApiPrincipal principal) {
        boolean isAdmin = "ADMIN".equals(principal.role());
        model.addAttribute("active", "hold-requests");
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
        model.addAttribute("roleName", isAdmin ? "Quản trị viên" : "Nhân viên lễ tân");
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("basePath", "/" + portal);
    }
}


