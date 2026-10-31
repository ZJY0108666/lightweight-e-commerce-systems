package com.ec.platform.profile;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
@PreAuthorize("hasRole('CONSUMER')")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ApiResponse<ProfileDto> get() {
        return ApiResponse.ok(profileService.getProfile());
    }

    @PutMapping
    public ApiResponse<ProfileDto> update(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok(profileService.updateNickname(request));
    }

    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        profileService.changePassword(request);
        return ApiResponse.ok();
    }
}
