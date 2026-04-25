package com.dtached.shared.application.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SlugServiceTest {

    private final SlugService slugService = new SlugService();

    @Test
    void slugify_collapsesSpacesAndLowercases() {
        assertThat(slugService.slugify("Toronto Thunder 2026"))
                .isEqualTo("toronto-thunder-2026");
    }

    @Test
    void slugify_stripsAccentsAsPgUnaccentDoes() {
        assertThat(slugService.slugify("Montréal Éclair"))
                .isEqualTo("montreal-eclair");
    }

    @Test
    void slugify_replacesPunctuationAndCollapsesRuns() {
        assertThat(slugService.slugify("!!hello --- world??"))
                .isEqualTo("hello-world");
    }

    @Test
    void slugify_nullOrBlank_returnsFallback() {
        assertThat(slugService.slugify(null)).isEqualTo("entry");
        assertThat(slugService.slugify("")).isEqualTo("entry");
        assertThat(slugService.slugify("   ")).isEqualTo("entry");
        assertThat(slugService.slugify("!!!")).isEqualTo("entry");
    }

    @Test
    void slugify_cap100Chars() {
        String huge = "a".repeat(250);
        assertThat(slugService.slugify(huge)).hasSize(100);
    }

    @Test
    void slugifyWithId_appendsId() {
        assertThat(slugService.slugifyWithId("Ottawa Outlaws", 42L))
                .isEqualTo("ottawa-outlaws-42");
    }

    @Test
    void slugifyWithId_nullId_throws() {
        assertThatThrownBy(() -> slugService.slugifyWithId("x", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
