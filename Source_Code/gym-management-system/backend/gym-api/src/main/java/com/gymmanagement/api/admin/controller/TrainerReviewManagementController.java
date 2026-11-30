package com.gymmanagement.api.admin.controller;

import com.gymmanagement.api.admin.member.GymApiMemberClient;
import com.gymmanagement.api.admin.member.MemberClientException;
import com.gymmanagement.api.admin.security.GymApiPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/trainer-reviews")
public class TrainerReviewManagementController {
    private final GymApiMemberClient client;
    public TrainerReviewManagementController(GymApiMemberClient client) { this.client = client; }

    @GetMapping
    public String index(@RequestParam(required = false) String query, @RequestParam(required = false) String trainerId,
            @RequestParam(required = false) String rating, @AuthenticationPrincipal GymApiPrincipal principal, Model model) {
        model.addAttribute("portal", "admin"); model.addAttribute("basePath", "/admin"); model.addAttribute("isAdmin", true);
        model.addAttribute("roleName", "Quản trị viên"); model.addAttribute("phone", principal.phone()); model.addAttribute("fullName", principal.fullName());
        model.addAttribute("query", query == null ? "" : query); model.addAttribute("selectedTrainerId", trainerId == null ? "" : trainerId); model.addAttribute("selectedRating", rating == null ? "" : rating);
        try {
            model.addAttribute("trainers", client.findTrainerOptions(principal));
            var reviews = client.getTrainerReviews(principal, query, trainerId, rating);
            model.addAttribute("reviews", reviews); model.addAttribute("stats", reviews.stats());
        } catch (MemberClientException e) { model.addAttribute("errorMessage", e.getMessage()); }
        return "reviews/index";
    }

    @GetMapping("/{reviewId}")
    public String detail(@PathVariable String reviewId, @AuthenticationPrincipal GymApiPrincipal principal, Model model) {
        model.addAttribute("portal", "admin"); model.addAttribute("basePath", "/admin"); model.addAttribute("isAdmin", true);
        model.addAttribute("roleName", "Quản trị viên"); model.addAttribute("phone", principal.phone()); model.addAttribute("fullName", principal.fullName());
        try { model.addAttribute("review", client.getTrainerReview(principal, reviewId)); }
        catch (MemberClientException e) { model.addAttribute("errorMessage", e.getMessage()); }
        return "reviews/detail";
    }
}
