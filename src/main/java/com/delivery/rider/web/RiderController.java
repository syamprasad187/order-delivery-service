package com.delivery.rider.web;

import com.delivery.rider.application.RiderLocationService;
import com.delivery.rider.domain.RiderLocation;
import com.delivery.rider.domain.RiderRepository;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import com.delivery.shared.geo.GeoPoint;
import com.delivery.shared.security.OnlyThisRider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/riders/{id}")
@Tag(name = "Riders")
class RiderController {

    private final RiderLocationService locationService;
    private final RiderRepository riders;

    RiderController(RiderLocationService locationService, RiderRepository riders) {
        this.locationService = locationService;
        this.riders = riders;
    }

    @PostMapping("/location")
    @OnlyThisRider
    @Operation(
            summary = "Report the rider's position",
            description = "Send this every 5 seconds. After 60 silent seconds the rider is offline and gets no offers.")
    GeoPoint reportLocation(@PathVariable UUID id, @Valid @RequestBody GeoPoint location) {
        locationService.report(List.of(new RiderLocation(id, location)));
        return location;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN') or (hasRole('RIDER') and #id == principal.id)")
    @Operation(summary = "Show a rider's capacity, position and whether they are online")
    RiderResponse get(@PathVariable UUID id) {
        return riders.findById(id)
                .map(rider -> RiderResponse.of(rider, locationService.locate(id).orElse(null)))
                .orElseThrow(() -> new ApplicationException(
                        ErrorCategory.NOT_FOUND, "RIDER_NOT_FOUND", "The rider does not exist"));
    }
}
