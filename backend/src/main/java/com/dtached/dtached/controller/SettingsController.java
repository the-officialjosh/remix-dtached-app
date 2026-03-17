package com.dtached.dtached.controller;

import com.dtached.dtached.repository.PlatformSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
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

    private final PlatformSettingRepository platformSettingRepository;

    /** Returns feature.* and nav.* settings as boolean map (no auth needed). */
    @Cacheable("featureFlags")
    @GetMapping("/features")
    public ResponseEntity<Map<String, Boolean>> getFeatureFlags() {
        var settings = platformSettingRepository.findAll();
        var map = new LinkedHashMap<String, Boolean>();
        for (var s : settings) {
            if (s.getSettingKey().startsWith("feature.")) {
                map.put(s.getSettingKey().replace("feature.", ""), "true".equals(s.getSettingValue()));
            } else if (s.getSettingKey().startsWith("nav.")) {
                map.put(s.getSettingKey(), "true".equals(s.getSettingValue()));
            }
        }
        return ResponseEntity.ok(map);
    }
}
