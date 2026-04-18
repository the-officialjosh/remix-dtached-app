package com.dtached.platform.application.service;

import com.dtached.platform.domain.entity.PlatformSetting;
import com.dtached.platform.infrastructure.repository.PlatformSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlatformSettingServiceTest {

    @Mock private PlatformSettingRepository platformSettingRepository;
    @InjectMocks private PlatformSettingService platformSettingService;

    private PlatformSetting setting(String key, String value) {
        return PlatformSetting.builder().settingKey(key).settingValue(value).build();
    }

    @Test
    void getFeatureFlags_returnsFeatureFlagsWithPrefixStripped() {
        when(platformSettingRepository.findAll()).thenReturn(List.of(
                setting("feature.registration", "true"),
                setting("feature.shop", "false")
        ));

        Map<String, Boolean> result = platformSettingService.getFeatureFlags();

        assertEquals(2, result.size());
        assertTrue(result.get("registration"));
        assertFalse(result.get("shop"));
        assertFalse(result.containsKey("feature.registration"));
    }

    @Test
    void getFeatureFlags_returnsNavKeysUnchanged() {
        when(platformSettingRepository.findAll()).thenReturn(List.of(
                setting("nav.teams", "true"),
                setting("nav.schedule", "false")
        ));

        Map<String, Boolean> result = platformSettingService.getFeatureFlags();

        assertEquals(2, result.size());
        assertTrue(result.get("nav.teams"));
        assertFalse(result.get("nav.schedule"));
    }

    @Test
    void getFeatureFlags_filtersOutUnrelatedSettings() {
        when(platformSettingRepository.findAll()).thenReturn(List.of(
                setting("feature.registration", "true"),
                setting("admin.maintenanceMode", "false"),
                setting("nav.schedule", "true")
        ));

        Map<String, Boolean> result = platformSettingService.getFeatureFlags();

        assertEquals(2, result.size());
        assertTrue(result.containsKey("registration"));
        assertTrue(result.containsKey("nav.schedule"));
        assertFalse(result.containsKey("admin.maintenanceMode"));
    }

    @Test
    void getFeatureFlags_returnsEmptyMap_whenNoSettings() {
        when(platformSettingRepository.findAll()).thenReturn(List.of());

        Map<String, Boolean> result = platformSettingService.getFeatureFlags();

        assertTrue(result.isEmpty());
    }

    @Test
    void getFeatureFlags_preservesInsertionOrder() {
        when(platformSettingRepository.findAll()).thenReturn(List.of(
                setting("feature.registration", "true"),
                setting("nav.teams", "false"),
                setting("feature.shop", "true")
        ));

        Map<String, Boolean> result = platformSettingService.getFeatureFlags();

        List<String> keys = List.copyOf(result.keySet());
        assertEquals("registration", keys.get(0));
        assertEquals("nav.teams", keys.get(1));
        assertEquals("shop", keys.get(2));
    }
}
