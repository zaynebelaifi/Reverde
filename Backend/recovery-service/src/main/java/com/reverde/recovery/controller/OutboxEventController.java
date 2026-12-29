package com.reverde.recovery.controller;

import com.reverde.recovery.dto.OutboxEventSummary;
import com.reverde.recovery.dto.PageResult;
import com.reverde.recovery.repository.OutboxDeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/events/outbox")
public class OutboxEventController {
    private final OutboxDeliveryService outbox;

    public OutboxEventController(OutboxDeliveryService outbox) {
        this.outbox = outbox;
    }

    @GetMapping
    @Operation(tags = {"Recovery integration"}, summary = "List recent outgoing event publication states",
        description = "PUBLISHED means RabbitMQ confirmed publication. Consumer processing is not confirmed here.")
    public List<OutboxEventSummary> latest(@RequestParam(defaultValue = "20") int limit) {
        return outbox.latest(limit);
    }

    @GetMapping("/page")
    @Operation(tags = {"Recovery integration"}, summary = "Browse outgoing event publication states")
    public PageResult<OutboxEventSummary> page(@RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return outbox.page(page, size);
    }
}
