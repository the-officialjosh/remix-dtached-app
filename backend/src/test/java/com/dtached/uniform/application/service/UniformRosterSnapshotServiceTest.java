package com.dtached.uniform.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UniformRosterSnapshotServiceTest {

    private final UniformRosterSnapshotService svc = new UniformRosterSnapshotService();

    @Test
    void buildFromTeam_copiesPlayerNameNumberAndSizes() {
        Team team = Team.builder().name("Bandits").build();
        Player alice = Player.builder()
                .firstName("Alice").lastName("Doe").number(7)
                .jerseySize("AM").shortsSize("AM").team(team).build();
        Player bob = Player.builder()
                .firstName("Bob").lastName("Smith").number(9)
                .jerseySize("AL").shortsSize("AL").team(team).build();
        team.getPlayers().add(alice);
        team.getPlayers().add(bob);

        UniformRequest req = UniformRequest.builder().team(team).build();

        List<UniformRequestRosterItem> items = svc.buildFromTeam(req, team);

        assertThat(items).hasSize(2);
        assertThat(items).extracting(UniformRequestRosterItem::getPlayerName)
                .containsExactlyInAnyOrder("Alice Doe", "Bob Smith");
        assertThat(items).allSatisfy(i -> assertThat(i.getUniformRequest()).isSameAs(req));
    }

    @Test
    void buildFromTeam_skipsPlayersMissingName() {
        Team team = Team.builder().name("Bandits").build();
        Player noName = Player.builder().firstName(null).lastName(null).number(1).build();
        team.getPlayers().add(noName);
        UniformRequest req = UniformRequest.builder().team(team).build();

        assertThat(svc.buildFromTeam(req, team)).isEmpty();
    }
}
