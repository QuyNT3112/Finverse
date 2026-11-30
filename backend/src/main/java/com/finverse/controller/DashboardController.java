package com.finverse.controller;

import com.finverse.dto.dashboard.DashboardResponse;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/finverse/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public ResponseEntity<DashboardResponse> getSummary(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(dashboardService.getSummary(principal.getUserId(), month));
    }
}
