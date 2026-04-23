package com.dtached.media.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StorageServiceDesignUploadTest {

    private StorageService svc;

    @BeforeEach
    void setup() {
        svc = new StorageService();
        ReflectionTestUtils.setField(svc, "enabled", false); // force "not configured"
    }

    @Test
    void rejectsUnsupportedMime() {
        ReflectionTestUtils.setField(svc, "enabled", true);
        MockMultipartFile bad = new MockMultipartFile(
                "file", "x.exe", "application/x-msdownload", new byte[]{0});
        assertThatThrownBy(() -> svc.putDesignUpload(bad, "uniform-requests/1/logo"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported MIME");
    }

    @Test
    void rejectsOversize() {
        ReflectionTestUtils.setField(svc, "enabled", true);
        byte[] big = new byte[51 * 1024 * 1024];
        MockMultipartFile big_ = new MockMultipartFile(
                "file", "x.pdf", "application/pdf", big);
        assertThatThrownBy(() -> svc.putDesignUpload(big_, "uniform-requests/1/logo"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("50 MB");
    }

    @Test
    void rejectsWhenNotEnabled() {
        MockMultipartFile ok = new MockMultipartFile(
                "file", "x.pdf", "application/pdf", new byte[]{0});
        assertThatThrownBy(() -> svc.putDesignUpload(ok, "uniform-requests/1/logo"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not configured");
    }
}
