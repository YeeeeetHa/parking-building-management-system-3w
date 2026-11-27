package com.parking_service.parking_service.owner;

import com.parking_service.parking_service.common.security.AccountPrincipal;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import com.parking_service.parking_service.owner.dto.OwnerProfileSetupRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Parking owner mandatory account setup endpoints ({@code /api/v1/owner/profile}).
 */
@RestController
@RequestMapping("/api/v1/owner/profile")
@PreAuthorize("hasRole('PARKING_OWNER')")
@RequiredArgsConstructor
public class OwnerProfileController {

    private final OwnerProfileService ownerProfileService;

    @GetMapping
    public Map<String, Object> getProfile(@AuthenticationPrincipal AccountPrincipal principal) {
        return ownerProfileService.getOwnerProfile(principal.accountId());
    }

    @PutMapping
    public Map<String, Object> updateProfile(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload OwnerProfileSetupRequest payload) {
        return ownerProfileService.updateOwnerProfile(principal.accountId(), payload);
    }
}
