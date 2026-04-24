package com.dtached.event.recap.application.service;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Builds the initial markdown draft for a new event recap by summarizing the
 * event's completed games (issue #807). Admins then edit and publish via #808.
 *
 * <p>Intentionally plain markdown — no HTML — so the same body can render on
 * the public recap page and in newsletter exports.</p>
 */
@Component
@RequiredArgsConstructor
public class RecapDraftGenerator {

    private final GameRepository gameRepository;

    public String generate(TournamentEvent event) {
        List<Game> games = gameRepository.findByEventId(event.getId()).stream()
                .filter(g -> "FINAL".equalsIgnoreCase(g.getStatus())
                        || "final".equalsIgnoreCase(g.getStatus()))
                .sorted(Comparator.comparing(
                        Game::getStartTime,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        StringBuilder md = new StringBuilder();
        md.append("# ").append(event.getName()).append(" — Recap\n\n");
        md.append("_").append(event.getStartDate())
                .append(" → ").append(event.getEndDate()).append("_\n\n");

        if (games.isEmpty()) {
            md.append("No final results recorded yet.\n");
            return md.toString();
        }

        md.append("## Final Scores\n\n");
        for (Game g : games) {
            String home = teamName(g, true);
            String away = teamName(g, false);
            int hs = g.getHomeScore() == null ? 0 : g.getHomeScore();
            int as = g.getAwayScore() == null ? 0 : g.getAwayScore();
            String winner = hs == as ? "Tie" : (hs > as ? home : away);
            md.append("- **").append(home).append("** ").append(hs)
                    .append(" — ").append(as).append(" **").append(away).append("**")
                    .append("  (Winner: ").append(winner).append(")\n");
        }

        return md.toString();
    }

    private static String teamName(Game g, boolean home) {
        var team = home ? g.getHomeTeam() : g.getAwayTeam();
        if (team == null) return home ? "Home" : "Away";
        try {
            return team.getName() == null ? (home ? "Home" : "Away") : team.getName();
        } catch (Exception ignored) {
            return home ? "Home" : "Away";
        }
    }
}
