package com.messenger.server.controller;

import com.messenger.server.service.ProfileService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    public record UpdateProfileRequest(
            Long userId,
            String name,
            String phone,
            String description,
            String avatarPath,
            Boolean hideActivity
    ) {}

    @GetMapping
    public ProfileService.ProfileView getProfile(@RequestParam("userId") Long userId) {
        return profileService.getProfile(userId);
    }

    @PutMapping
    public ProfileService.ProfileView updateProfile(@RequestBody UpdateProfileRequest req) {
        return profileService.updateProfile(
                req == null ? null : req.userId(),
                req == null ? null : req.name(),
                req == null ? null : req.phone(),
                req == null ? null : req.description(),
                req == null ? null : req.avatarPath(),
                req != null && Boolean.TRUE.equals(req.hideActivity())
        );
    }
}
