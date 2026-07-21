package com.shield.analytics.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shield.analytics.api.dto.UniqueUsersResponse;
import com.shield.analytics.service.AnalyticsService;

@RestController
@RequestMapping("/analytics")
public class AnalyticsController {

    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) {
        this.service = service;
    }

    @GetMapping("/daily")
    public UniqueUsersResponse daily(@RequestParam String date) {
        return new UniqueUsersResponse(date, service.getDailyUniqueUsers(date));
    }

    @GetMapping("/monthly")
    public UniqueUsersResponse monthly(@RequestParam String month) {
        return new UniqueUsersResponse(month, service.getMonthlyUniqueUsers(month));
    }
}
