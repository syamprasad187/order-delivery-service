package com.delivery.payment.web;

import com.delivery.payment.application.PaymentService;
import com.delivery.payment.application.WebhookSignatureVerifier;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
@Tag(name = "Payments")
class PaymentWebhookController {

    private final WebhookSignatureVerifier signatureVerifier;
    private final PaymentWebhookParser parser;
    private final PaymentService paymentService;

    PaymentWebhookController(
            WebhookSignatureVerifier signatureVerifier, PaymentWebhookParser parser, PaymentService paymentService) {
        this.signatureVerifier = signatureVerifier;
        this.parser = parser;
        this.paymentService = paymentService;
    }

    @PostMapping("/webhook")
    @SecurityRequirements
    @Operation(
            summary = "Receive a signed event from the payment provider",
            description = "Sending the same event again returns 200 and changes nothing.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(schema = @Schema(implementation = PaymentWebhookRequest.class))))
    WebhookReceipt receive(
            @Parameter(required = true, description = "t=<unix seconds>,v1=<hex HMAC-SHA256 of \"<t>.<raw body>\">")
            @RequestHeader(name = "X-Signature", required = false) String signature,
            @RequestBody byte[] body) {
        signatureVerifier.verify(signature, body);
        parser.parse(body).ifPresent(paymentService::process);
        return new WebhookReceipt(true);
    }

    record WebhookReceipt(boolean received) {
    }
}
