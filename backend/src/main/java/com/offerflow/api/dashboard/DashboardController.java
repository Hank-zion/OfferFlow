package com.offerflow.api.dashboard;

import com.offerflow.api.dashboard.DashboardService.DashboardSummary;
import com.offerflow.api.user.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping
    public DashboardSummary summary(@AuthenticationPrincipal CurrentUser user) {
        return service.summarize(user.user().getId());
    }
}
