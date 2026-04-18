package com.dtached.platform.api.controller;

import com.dtached.platform.application.service.PlatformSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Public settings controller — returns feature visibility flags
 * without requiring authentication. Used by the frontend to decide
 * which nav items / sections to show.
 */
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class SettingsController {

    private final PlatformSettingService platformSettingService;

    /** Returns feature.* and nav.* settings as boolean map (no auth needed). */
    @Cacheable("featureFlags")
    @GetMapping("/features")
    public ResponseEntity<Map<String, Boolean>> getFeatureFlags() {
        return ResponseEntity.ok(platformSettingService.getFeatureFlags());
    }
}
