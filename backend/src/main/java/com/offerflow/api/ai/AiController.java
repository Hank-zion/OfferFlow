package com.offerflow.api.ai;

import com.offerflow.api.user.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/applications/{applicationId}")
public class AiController {

    private final AiService service;
    private final AiRateLimiter rateLimiter;

    public AiController(AiService service, AiRateLimiter rateLimiter) {
        this.service = service;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/interview-questions")
    public AiResponses.InterviewQuestions interviewQuestions(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable Long applicationId) {
        rateLimiter.check(user.user().getId());
        return service.interviewQuestions(user.user().getId(), applicationId);
    }

    @PostMapping("/review-summary")
    public AiResponses.ReviewSummary reviewSummary(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable Long applicationId) {
        rateLimiter.check(user.user().getId());
        return service.reviewSummary(user.user().getId(), applicationId);
    }

    @PostMapping("/follow-up")
    public AiResponses.FollowUpSuggestion followUp(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable Long applicationId) {
        rateLimiter.check(user.user().getId());
        return service.followUpSuggestion(user.user().getId(), applicationId);
    }
}
