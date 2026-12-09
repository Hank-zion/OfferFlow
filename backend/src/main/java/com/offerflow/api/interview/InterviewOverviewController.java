package com.offerflow.api.interview;

import com.offerflow.api.interview.dto.InterviewOverviewResponse;
import com.offerflow.api.user.CurrentUser;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/interviews")
public class InterviewOverviewController {

    private final InterviewOverviewService service;

    public InterviewOverviewController(InterviewOverviewService service) {
        this.service = service;
    }

    @GetMapping
    public List<InterviewOverviewResponse> list(@AuthenticationPrincipal CurrentUser user) {
        return service.list(user.user().getId());
    }
}
