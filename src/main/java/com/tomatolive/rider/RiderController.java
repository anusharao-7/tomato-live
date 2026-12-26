package com.tomatolive.rider;

import com.tomatolive.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/riders")
public class RiderController {

    private final RiderLocationService riderLocationService;
    private final RiderOfferService riderOfferService;

    public RiderController(
            RiderLocationService riderLocationService,
            RiderOfferService riderOfferService
    ) {
        this.riderLocationService = riderLocationService;
        this.riderOfferService = riderOfferService;
    }

    @PostMapping("/{id}/location")
    public ResponseEntity<ApiResponse<Void>> updateLocation(
            @PathVariable UUID id,
            @Valid @RequestBody RiderLocationRequest request,
            Authentication authentication
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        riderLocationService.updateLocation(id, userId, request);

        return ResponseEntity.ok(
                ApiResponse.success("Rider location updated", null)
        );
    }

    @GetMapping("/{id}/offers")
    public ResponseEntity<ApiResponse<List<RiderOfferResponse>>> getOffers(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        List<RiderOfferResponse> offers =
                riderOfferService.getOffers(id, userId);

        return ResponseEntity.ok(
                ApiResponse.success("Rider offers retrieved", offers)
        );
    }

    @PostMapping("/{id}/offers/{offerId}/accept")
    public ResponseEntity<ApiResponse<Void>> acceptOffer(
            @PathVariable UUID id,
            @PathVariable UUID offerId,
            Authentication authentication
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        riderOfferService.acceptOffer(id, offerId, userId);

        return ResponseEntity.ok(
                ApiResponse.success("Offer accepted successfully", null)
        );
    }
}