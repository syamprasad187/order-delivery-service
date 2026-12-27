package com.delivery.dispatch.web;

import com.delivery.dispatch.application.OfferService;
import com.delivery.dispatch.domain.Offer;
import com.delivery.shared.security.OnlyThisRider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/riders/{id}/offers")
@Tag(name = "Offers")
class OfferController {

    private final OfferService offerService;

    OfferController(OfferService offerService) {
        this.offerService = offerService;
    }

    @GetMapping
    @OnlyThisRider
    @Operation(summary = "List the orders the rider can accept right now")
    OffersResponse list(@PathVariable UUID id) {
        return new OffersResponse(offerService.findOpen(id).stream().map(OfferResponse::from).toList());
    }

    @PostMapping("/{offerId}/accept")
    @OnlyThisRider
    @Operation(
            summary = "Accept an offered order",
            description = "Returns 409 OFFER_EXPIRED after 30 seconds, because the order has moved to the next rider.")
    OfferResponse accept(@PathVariable UUID id, @PathVariable UUID offerId) {
        return OfferResponse.from(offerService.accept(id, offerId));
    }

    record OffersResponse(List<OfferResponse> offers) {
    }

    record OfferResponse(UUID offerId, UUID orderId) {

        private static OfferResponse from(Offer offer) {
            return new OfferResponse(offer.id(), offer.orderId());
        }
    }
}
