package com.ec.platform.health;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health-profile")
@PreAuthorize("hasRole('CONSUMER')")
public class HealthProfileController {

    private final HealthProfileService healthProfileService;

    public HealthProfileController(HealthProfileService healthProfileService) {
        this.healthProfileService = healthProfileService;
    }

    @GetMapping
    public ApiResponse<HealthProfileDto> get() {
        return ApiResponse.ok(healthProfileService.getProfile());
    }

    @PutMapping
    public ApiResponse<HealthProfileDto> save(@Valid @RequestBody SaveHealthProfileRequest request) {
        return ApiResponse.ok(healthProfileService.save(request));
    }
}
