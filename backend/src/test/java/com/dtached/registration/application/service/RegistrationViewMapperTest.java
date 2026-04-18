package com.dtached.registration.application.service;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.registration.domain.value.RegistrationView;

import com.dtached.event.domain.entity.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

class RegistrationViewMapperTest {

    @Test
    void toTeamView_mapsAllFieldsIncludingAssignedPlayerIds() {
        TournamentEvent event = TournamentEvent.builder().id(42L).name("Summer Cup").build();
        EventDivision division = EventDivision.builder().id(3L).name("U18").build();
        Team team = Team.builder().id(7L).name("Hawks").build();
        EventPackage pkg = EventPackage.builder().id(11L).name("Gold")
                .price(new BigDecimal("150.00")).scope("TEAM").event(event).build();
        Player p1 = Player.builder().id(101L).build();
        Player p2 = Player.builder().id(102L).build();

        EventRegistration reg = EventRegistration.builder()
                .id(1L)
                .event(event).division(division).team(team).selectedPackage(pkg)
                .status("PENDING").paymentStatus("UNPAID")
                .rosterLocked(false).purchasedSlots(0).paidSlots(0)
                .registeredAt(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();
        reg.setRegistrationPlayers(List.of(
                EventRegistrationPlayer.builder().eventRegistration(reg).player(p1).build(),
                EventRegistrationPlayer.builder().eventRegistration(reg).player(p2).build()
        ));

        RegistrationView.TeamView tv = RegistrationViewMapper.toTeamView(reg);

        assertEquals(1L, tv.id());
        assertEquals(42L, tv.eventId());
        assertEquals("Summer Cup", tv.eventName());
        assertEquals("PENDING", tv.status());
        assertEquals("UNPAID", tv.paymentStatus());
        assertEquals(7L, tv.teamId());
        assertEquals("Hawks", tv.teamName());
        assertEquals(3L, tv.divisionId());
        assertEquals("U18", tv.divisionName());
        assertEquals(11L, tv.packageId());
        assertEquals("Gold", tv.packageName());
        assertEquals(new BigDecimal("150.00"), tv.packagePrice());
        assertEquals("2026-01-15T10:00", tv.registeredAt());
        assertEquals(List.of(101L, 102L), tv.assignedPlayerIds());
    }

    @Test
    void toTeamView_handlesNullOptionalRelations() {
        TournamentEvent event = TournamentEvent.builder().id(42L).name("Summer Cup").build();
        Team team = Team.builder().id(7L).name("Hawks").build();
        EventRegistration reg = EventRegistration.builder()
                .id(1L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();
        reg.setRegistrationPlayers(List.of());

        RegistrationView.TeamView tv = RegistrationViewMapper.toTeamView(reg);

        assertNull(tv.divisionId());
        assertNull(tv.divisionName());
        assertNull(tv.packageId());
        assertNull(tv.packageName());
        assertNull(tv.packagePrice());
        assertEquals(List.of(), tv.assignedPlayerIds());
    }

    @Test
    void toIndividualView_mapsAllFields() {
        TournamentEvent event = TournamentEvent.builder().id(42L).name("Summer Cup").build();
        User user = User.builder().id(77L).firstName("Jane").lastName("Doe").build();
        EventDivision division = EventDivision.builder().id(3L).name("U18").build();
        EventPackage pkg = EventPackage.builder().id(12L).name("Player Entry").build();

        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(5L).event(event).user(user).division(division).eventPackage(pkg)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .jerseySize("L").shortsSize("M").category("SKILLS")
                .hasTeam(false).videoUrl(null).notes("solo")
                .registeredAt(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();

        RegistrationView.IndividualView iv = RegistrationViewMapper.toIndividualView(reg);

        assertEquals(5L, iv.id());
        assertEquals(42L, iv.eventId());
        assertEquals("Summer Cup", iv.eventName());
        assertEquals(77L, iv.userId());
        assertEquals("Jane Doe", iv.userName());
        assertEquals("L", iv.jerseySize());
        assertEquals("M", iv.shortsSize());
        assertEquals("SKILLS", iv.category());
        assertEquals(false, iv.hasTeam());
        assertEquals("solo", iv.notes());
        assertEquals(3L, iv.divisionId());
        assertEquals("U18", iv.divisionName());
        assertEquals(12L, iv.packageId());
        assertEquals("Player Entry", iv.packageName());
    }

    @Test
    void toTeamAssignedView_mapsFromCoachAssignedRoster() {
        TournamentEvent event = TournamentEvent.builder().id(42L).name("Summer Cup").build();
        EventDivision division = EventDivision.builder().id(3L).name("U18").build();
        Team team = Team.builder().id(7L).name("Hawks").build();
        EventRegistration teamReg = EventRegistration.builder()
                .id(1L).event(event).team(team).division(division)
                .status("ACCEPTED").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();
        EventRegistrationPlayer slot = EventRegistrationPlayer.builder()
                .id(99L).eventRegistration(teamReg)
                .cardCoveragePurchased(true)
                .build();

        RegistrationView.TeamAssignedView av = RegistrationViewMapper.toTeamAssignedView(slot);

        assertEquals(1L, av.id());  // the parent team reg id, not the slot id
        assertEquals(42L, av.eventId());
        assertEquals("Summer Cup", av.eventName());
        assertEquals("ACCEPTED", av.status());
        assertEquals("COVERED", av.paymentStatus());  // because coverage purchased
        assertEquals(7L, av.teamId());
        assertEquals("Hawks", av.teamName());
        assertEquals(3L, av.divisionId());
        assertEquals("U18", av.divisionName());
    }

    @Test
    void toTeamAssignedView_paymentStatusIsTeamManagedWithoutCoverage() {
        TournamentEvent event = TournamentEvent.builder().id(42L).name("E").build();
        Team team = Team.builder().id(7L).name("T").build();
        EventRegistration teamReg = EventRegistration.builder()
                .id(1L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                .build();
        EventRegistrationPlayer slot = EventRegistrationPlayer.builder()
                .id(99L).eventRegistration(teamReg)
                .cardCoveragePurchased(false)
                .build();

        RegistrationView.TeamAssignedView av = RegistrationViewMapper.toTeamAssignedView(slot);

        assertEquals("TEAM_MANAGED", av.paymentStatus());
    }
}
