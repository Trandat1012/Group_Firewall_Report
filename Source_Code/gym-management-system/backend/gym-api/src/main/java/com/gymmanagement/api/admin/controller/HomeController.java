package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final GymApiMemberClient client;

    public HomeController(GymApiMemberClient client) {
        this.client = client;
    }

    @GetMapping("/")
    public String home(Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        return isAdmin ? "redirect:/admin" : "redirect:/staff";
    }

    @GetMapping("/admin")
    public String admin(@AuthenticationPrincipal GymApiPrincipal principal, Model model) {
        addDashboardModel(model, principal, "Quản trị viên", "Khu vực quản trị hệ thống");
        try {
            var stats = client.getTodayCheckInStats(principal);
            if (stats != null) {
                model.addAttribute("opsStats", stats);
            }
        } catch (Exception ignored) {
            // Dashboard can still render even if operations service has error
        }
        return "index";
    }

    @GetMapping("/staff")
    public String staff(@AuthenticationPrincipal GymApiPrincipal principal, Model model) {
        addDashboardModel(model, principal, "Nhân viên lễ tân", "Khu vực vận hành phòng tập");
        try {
            var stats = client.getTodayCheckInStats(principal);
            if (stats != null) {
                model.addAttribute("opsStats", stats);
            }
        } catch (Exception ignored) {
            // Dashboard can still render even if operations service has error
        }
        return "index";
    }

    @GetMapping("/login")
    public String login(Authentication authentication) {
        boolean signedIn = authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
        return signedIn ? "redirect:/" : "login";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "access-denied";
    }

    private void addDashboardModel(Model model, GymApiPrincipal principal, String roleName, String heading) {
        boolean isAdmin = "ADMIN".equals(principal.role());
        model.addAttribute("roleName", roleName);
        model.addAttribute("heading", heading);
        model.addAttribute("phone", principal.phone());
        model.addAttribute("fullName", principal.fullName());
        model.addAttribute("email", principal.email());
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("portal", isAdmin ? "admin" : "staff");
        model.addAttribute("basePath", isAdmin ? "/admin" : "/staff");
    }
}
