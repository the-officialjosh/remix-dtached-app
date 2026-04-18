package com.dtached.platform.application.service;

import com.dtached.platform.infrastructure.repository.PlatformSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PlatformSettingService {

    private final PlatformSettingRepository platformSettingRepository;

    /**
     * Returns a map of feature.* and nav.* platform settings as boolean values.
     * Strips the "feature." prefix from feature keys; nav.* keys are kept as-is.
     */
    public Map<String, Boolean> getFeatureFlags() {
        var settings = platformSettingRepository.findAll();
        var map = new LinkedHashMap<String, Boolean>();
        for (var s : settings) {
            if (s.getSettingKey().startsWith("feature.")) {
                map.put(s.getSettingKey().replace("feature.", ""), "true".equals(s.getSettingValue()));
            } else if (s.getSettingKey().startsWith("nav.")) {
                map.put(s.getSettingKey(), "true".equals(s.getSettingValue()));
            }
        }
        return map;
    }
}
