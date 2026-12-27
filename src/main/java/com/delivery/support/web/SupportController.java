package com.delivery.support.web;

import com.delivery.shared.security.AuthenticatedUser;
import com.delivery.support.application.OrderReport;
import com.delivery.support.application.OrderReportService;
import com.delivery.support.application.SupportAnswer;
import com.delivery.support.application.SupportService;
import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support")
@Tag(name = "Support")
class SupportController {

    private final SupportService supportService;
    private final OrderReportService reportService;

    SupportController(SupportService supportService, OrderReportService reportService) {
        this.supportService = supportService;
        this.reportService = reportService;
    }

    @PostMapping("/ask")
    @Operation(
            summary = "Ask where an order is or why it is late",
            description = "The AI words the answer, but the report next to it always comes from the database. "
                    + "Without an order_id, the customer's latest orders are searched. "
                    + "Limited to 20 questions per minute.")
    SupportAnswer ask(@Valid @RequestBody AskRequest request, @AuthenticationPrincipal AuthenticatedUser user) {
        return supportService.ask(user, request.question(), request.orderId());
    }

    @GetMapping("/delays")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List late orders with the reasons, for the operations team")
    List<OrderReport> delays() {
        return reportService.findDelayed();
    }

    record AskRequest(@NotBlank @Size(max = 500) @JsonAlias("message") String question, @Nullable UUID orderId) {
    }
}
