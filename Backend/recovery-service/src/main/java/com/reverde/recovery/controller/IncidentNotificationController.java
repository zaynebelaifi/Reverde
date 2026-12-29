package com.reverde.recovery.controller;

import com.reverde.recovery.domain.IncidentNotification;
import com.reverde.recovery.dto.PageResult;
import com.reverde.recovery.service.IncidentNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications/incidents")
public class IncidentNotificationController {
    private final IncidentNotificationService notifications;

    public IncidentNotificationController(IncidentNotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    @Operation(tags = {"Incident integration"}, summary = "List recent verified incident notifications received from Incident")
    public List<IncidentNotification> latest(@RequestParam(defaultValue = "20") int limit) {
        return notifications.latest(limit);
    }

    @GetMapping("/page")
    @Operation(tags = {"Incident integration"}, summary = "Browse received incident notifications")
    public PageResult<IncidentNotification> page(@RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return notifications.page(page, size);
    }
}
