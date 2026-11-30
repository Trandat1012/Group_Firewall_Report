package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.GymApiMemberClient.AccessScanPayload;
import com.gymmanagement.api.admin.member.GymApiMemberClient.AccessScanView;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("/{portal:admin|staff}/access-scan")
public class AccessScanManagementController {
    private final GymApiMemberClient client;

    public AccessScanManagementController(GymApiMemberClient client) {
        this.client = client;
    }

    @GetMapping
    public String page(
            @PathVariable String portal,
            @AuthenticationPrincipal GymApiPrincipal principal,
            Model model) {
        addShell(model, portal, principal);
        return "access-scan/index";
    }

    @PostMapping
    @ResponseBody
    public ResponseEntity<AccessScanView> scan(
            @PathVariable String portal,
            @RequestParam String token,
            @RequestParam(defaultValue = "Quầy lễ tân") String gate,
            @AuthenticationPrincipal GymApiPrincipal principal) {
        try {
            AccessScanView response = client.scanAccessQr(
                    principal,
                    new AccessScanPayload(token.trim(), gate.trim()));
            return ResponseEntity.ok(response);
        } catch (MemberClientException exception) {
            return ResponseEntity.badRequest().body(new AccessScanView(
                    false,
                    exception.getMessage(),
                    null,
                    null,
                    false,
                    false));
        }
    }

    private void addShell(Model model, String portal, GymApiPrincipal principal) {
        model.addAttribute("portal", portal);
        model.addAttribute("basePath", "/" + portal);
        model.addAttribute("isAdmin", "ADMIN".equals(principal.role()));
        model.addAttribute("roleName", "ADMIN".equals(principal.role())
                ? "Quản trị viên"
                : "Nhân viên lễ tân");
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
    }
}
