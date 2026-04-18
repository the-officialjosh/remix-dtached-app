package com.dtached.registration.application.service;
import com.dtached.registration.domain.value.RegistrationCounts;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationCountsTest {

    @Test
    void of_sumsTeamsAndIndividuals() {
        RegistrationCounts c = RegistrationCounts.of(5, 8);

        assertEquals(5, c.teams());
        assertEquals(8, c.individuals());
        assertEquals(13, c.total());
    }

    @Test
    void of_handlesZero() {
        RegistrationCounts c = RegistrationCounts.of(0, 0);

        assertEquals(0, c.total());
    }
}
