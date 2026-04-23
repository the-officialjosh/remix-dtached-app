package com.dtached.uniform.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class UniformRosterSnapshotService {

    public List<UniformRequestRosterItem> buildFromTeam(UniformRequest request, Team team) {
        List<UniformRequestRosterItem> items = new ArrayList<>();
        if (team == null || team.getPlayers() == null) return items;
        for (Player p : team.getPlayers()) {
            String name = buildName(p);
            if (name == null) continue;
            items.add(UniformRequestRosterItem.builder()
                    .uniformRequest(request)
                    .player(p)
                    .playerName(name)
                    .jerseyNumber(p.getNumber() == 0 ? null : p.getNumber())
                    .jerseySize(p.getJerseySize())
                    .shortsSize(p.getShortsSize())
                    .build());
        }
        return items;
    }

    private String buildName(Player p) {
        if (p == null) return null;
        String first = safe(p.getFirstName());
        String last = safe(p.getLastName());
        if (first.isBlank() && last.isBlank()) return null;
        return (first + " " + last).trim();
    }

    private String safe(String s) {
        return Objects.toString(s, "").trim();
    }
}
