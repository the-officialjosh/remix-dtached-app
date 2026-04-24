package com.dtached.ranking.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.ranking.api.response.PlayerRankingEntryDTO;
import com.dtached.ranking.api.response.RankingExplanation;
import com.dtached.ranking.api.response.TeamRankingEntryDTO;
import com.dtached.ranking.domain.entity.RankingEntry;
import com.dtached.ranking.domain.entity.RankingSnapshot;
import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import com.dtached.ranking.infrastructure.repository.RankingEntryRepository;
import com.dtached.ranking.infrastructure.repository.RankingSnapshotRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read-side service for ranking snapshots. Resolves the latest snapshot for
 * a scope, hydrates each {@link RankingEntry} with display data from the
 * subject table (team / player), and returns DTOs ready for the public
 * ranking pages.
 *
 * <p>Plan F.2 (issue #750) for team rankings; F.3 (issue #755) extends with
 * player rankings using the same pattern.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RankingService {

    private final RankingSnapshotRepository rankingSnapshotRepository;
    private final RankingEntryRepository rankingEntryRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final RankingOverrideService rankingOverrideService;
    private final ObjectMapper objectMapper;

    /**
     * Returns the team rankings for the latest snapshot in scope, optionally
     * trimmed to {@code limit} entries.
     */
    @Transactional(readOnly = true)
    public List<TeamRankingEntryDTO> getTeamRankings(
            RankingScopeType scopeType,
            String scopeRef,
            Integer season,
            Integer limit) {

        Optional<RankingSnapshot> latest = findLatestSnapshot(scopeType, scopeRef, season);
        if (latest.isEmpty()) {
            return Collections.emptyList();
        }
        List<RankingEntry> entries = rankingEntryRepository
                .findBySnapshotIdOrderByRankAsc(latest.get().getId());

        // Filter to TEAM subjects (a snapshot is one subject type per call,
        // but defensively skip mismatches).
        List<RankingEntry> teamEntries = entries.stream()
                .filter(e -> e.getSubjectType() == RankingSubjectType.TEAM)
                .collect(Collectors.toList());

        Map<Long, Team> teamsById = teamRepository.findAllById(
                        teamEntries.stream().map(RankingEntry::getSubjectId).toList())
                .stream().collect(Collectors.toMap(Team::getId, Function.identity()));

        Map<String, Integer> overrides = rankingOverrideService.overrideMap(
                scopeType, scopeRef, season, RankingSubjectType.TEAM);

        List<TeamRankingEntryDTO> dtos = teamEntries.stream()
                .map(e -> toTeamDto(e, teamsById.get(e.getSubjectId())))
                .filter(java.util.Objects::nonNull)
                .map(dto -> applyTeamOverride(dto, overrides))
                .sorted(java.util.Comparator.comparingInt(TeamRankingEntryDTO::getRank))
                .toList();

        if (limit != null && limit > 0 && dtos.size() > limit) {
            dtos = dtos.subList(0, limit);
        }
        return dtos;
    }

    private TeamRankingEntryDTO applyTeamOverride(
            TeamRankingEntryDTO dto, Map<String, Integer> overrides) {
        Integer override = overrides.get(RankingSubjectType.TEAM + ":" + dto.getTeamId());
        if (override != null) dto.setRank(override);
        return dto;
    }

    private Optional<RankingSnapshot> findLatestSnapshot(
            RankingScopeType scopeType, String scopeRef, Integer season) {
        List<RankingSnapshot> hits = rankingSnapshotRepository
                .findLatestByScope(scopeType, scopeRef, season, PageRequest.of(0, 1));
        return hits.isEmpty() ? Optional.empty() : Optional.of(hits.get(0));
    }

    private TeamRankingEntryDTO toTeamDto(RankingEntry entry, Team team) {
        if (team == null) {
            // Subject id no longer resolves — likely a deleted team. Skip
            // rather than render a ghost row.
            return null;
        }
        return TeamRankingEntryDTO.builder()
                .entryId(entry.getId())
                .rank(entry.getRank())
                .score(entry.getScore())
                .teamId(team.getId())
                .teamName(team.getName())
                .teamSlug(team.getSlug())
                .teamLogoUrl(team.getLogoUrl())
                .city(team.getCity())
                .provinceState(team.getProvinceState())
                .explanation(deserializeExplanation(entry.getExplanationJson()))
                .build();
    }

    /**
     * Returns the player rankings for the latest snapshot in scope, optionally
     * trimmed to {@code limit} entries. Plan F.3 (issue #755).
     *
     * <p>F.4 (#759) adds post-filters: {@code teamId} and {@code position} —
     * applied after resolving the subject so the filter decisions ride on the
     * already-hydrated player row. The filters are intentionally not baked
     * into the snapshot; re-rank on filter change would be misleading, the
     * stored rank reflects the whole scope.
     */
    @Transactional(readOnly = true)
    public List<PlayerRankingEntryDTO> getPlayerRankings(
            RankingScopeType scopeType,
            String scopeRef,
            Integer season,
            Long teamId,
            String position,
            Integer limit) {

        Optional<RankingSnapshot> latest = findLatestSnapshot(scopeType, scopeRef, season);
        if (latest.isEmpty()) {
            return Collections.emptyList();
        }
        List<RankingEntry> entries = rankingEntryRepository
                .findBySnapshotIdOrderByRankAsc(latest.get().getId());

        List<RankingEntry> playerEntries = entries.stream()
                .filter(e -> e.getSubjectType() == RankingSubjectType.PLAYER)
                .collect(Collectors.toList());

        Map<Long, Player> playersById = playerRepository.findAllById(
                        playerEntries.stream().map(RankingEntry::getSubjectId).toList())
                .stream().collect(Collectors.toMap(Player::getId, Function.identity()));

        Map<String, Integer> overrides = rankingOverrideService.overrideMap(
                scopeType, scopeRef, season, RankingSubjectType.PLAYER);

        List<PlayerRankingEntryDTO> dtos = playerEntries.stream()
                .map(e -> toPlayerDto(e, playersById.get(e.getSubjectId())))
                .filter(java.util.Objects::nonNull)
                .filter(dto -> teamId == null || teamId.equals(dto.getTeamId()))
                .filter(dto -> position == null || position.isBlank()
                        || position.equalsIgnoreCase(dto.getPosition()))
                .map(dto -> applyPlayerOverride(dto, overrides))
                .sorted(java.util.Comparator.comparingInt(PlayerRankingEntryDTO::getRank))
                .toList();

        if (limit != null && limit > 0 && dtos.size() > limit) {
            dtos = dtos.subList(0, limit);
        }
        return dtos;
    }

    private PlayerRankingEntryDTO applyPlayerOverride(
            PlayerRankingEntryDTO dto, Map<String, Integer> overrides) {
        Integer override = overrides.get(RankingSubjectType.PLAYER + ":" + dto.getPlayerId());
        if (override != null) dto.setRank(override);
        return dto;
    }

    private PlayerRankingEntryDTO toPlayerDto(RankingEntry entry, Player player) {
        if (player == null) {
            // Subject id no longer resolves — treat as a deleted player and skip.
            return null;
        }
        Team team = player.getTeam();
        return PlayerRankingEntryDTO.builder()
                .entryId(entry.getId())
                .rank(entry.getRank())
                .score(entry.getScore())
                .playerId(player.getId())
                .firstName(player.getFirstName())
                .lastName(player.getLastName())
                .scoutingSlug(player.getScoutingSlug())
                .position(player.getPosition())
                .jerseyNumber(player.getNumber())
                .photoUrl(player.getPhotoUrl())
                .teamId(team == null ? null : team.getId())
                .teamName(team == null ? null : team.getName())
                .teamSlug(team == null ? null : team.getSlug())
                .explanation(deserializeExplanation(entry.getExplanationJson()))
                .build();
    }

    RankingExplanation deserializeExplanation(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, RankingExplanation.class);
        } catch (JsonProcessingException e) {
            log.warn("Failed to parse ranking explanation: {}", e.getMessage());
            return null;
        }
    }
}
