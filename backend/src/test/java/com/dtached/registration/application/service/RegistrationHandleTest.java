package com.dtached.registration.application.service;
import com.dtached.registration.domain.value.RegistrationHandle;
import com.dtached.registration.domain.value.RegistrationView;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationHandleTest {

    @Test
    void teamFactory_createsTeamKindHandle() {
        RegistrationHandle handle = RegistrationHandle.team(17L);

        assertEquals(RegistrationView.Kind.TEAM, handle.kind());
        assertEquals(17L, handle.id());
    }

    @Test
    void individualFactory_createsIndividualKindHandle() {
        RegistrationHandle handle = RegistrationHandle.individual(42L);

        assertEquals(RegistrationView.Kind.INDIVIDUAL, handle.kind());
        assertEquals(42L, handle.id());
    }

    @Test
    void rejectsTeamAssignedKind_whichIsNotMutable() {
        // TEAM_ASSIGNED is a read-only projection; no handle should exist for it
        assertThrows(IllegalArgumentException.class,
                () -> new RegistrationHandle(RegistrationView.Kind.TEAM_ASSIGNED, 1L));
    }

    @Test
    void parse_acceptsTeamToken() {
        RegistrationHandle parsed = RegistrationHandle.parse("TEAM:17");

        assertEquals(RegistrationView.Kind.TEAM, parsed.kind());
        assertEquals(17L, parsed.id());
    }

    @Test
    void parse_acceptsIndividualToken() {
        RegistrationHandle parsed = RegistrationHandle.parse("INDIVIDUAL:42");

        assertEquals(RegistrationView.Kind.INDIVIDUAL, parsed.kind());
        assertEquals(42L, parsed.id());
    }

    @Test
    void parse_rejectsMalformedToken() {
        assertThrows(IllegalArgumentException.class, () -> RegistrationHandle.parse(""));
        assertThrows(IllegalArgumentException.class, () -> RegistrationHandle.parse("TEAM"));
        assertThrows(IllegalArgumentException.class, () -> RegistrationHandle.parse("TEAM:notanumber"));
        assertThrows(IllegalArgumentException.class, () -> RegistrationHandle.parse("WRONG:1"));
        assertThrows(IllegalArgumentException.class, () -> RegistrationHandle.parse("TEAM_ASSIGNED:1"));
    }

    @Test
    void toToken_roundTripsThroughParse() {
        RegistrationHandle original = RegistrationHandle.team(99L);
        String token = original.toToken();
        RegistrationHandle back = RegistrationHandle.parse(token);

        assertEquals(original, back);
        assertEquals("TEAM:99", token);
    }

    @Test
    void requiresNonNullFields() {
        assertThrows(NullPointerException.class, () -> new RegistrationHandle(null, 1L));
        assertThrows(NullPointerException.class,
                () -> new RegistrationHandle(RegistrationView.Kind.TEAM, null));
    }
}
