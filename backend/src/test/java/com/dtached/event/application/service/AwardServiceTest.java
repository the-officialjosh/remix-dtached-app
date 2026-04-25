package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.request.CreateAwardRequest;
import com.dtached.event.api.response.AwardDTO;
import com.dtached.event.api.response.AwardTypeDTO;
import com.dtached.event.domain.entity.Award;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.AwardType;
import com.dtached.event.infrastructure.repository.AwardRepository;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link AwardService} (E.10 / #835, E.11 / #851).
 */
@ExtendWith(MockitoExtension.class)
class AwardServiceTest {

    @Mock private AwardRepository awardRepository;
    @Mock private EventRepository eventRepository;
    @Mock private EventDivisionRepository divisionRepository;
    @Mock private GameRepository gameRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditService auditService;

    @InjectMocks private AwardService service;

    @Test
    void create_rejects_whenRequiresGameButNoGameProvided() {
        TournamentEvent event = newEvent(1L, "7v7");
        Player player = newPlayer(2L, "Alice", null);
        User caller = newCaller("admin@x.io", 7L);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(playerRepository.findById(2L)).thenReturn(Optional.of(player));
        when(userRepository.findByEmail("admin@x.io")).thenReturn(Optional.of(caller));

        CreateAwardRequest req = CreateAwardRequest.builder()
                .awardType(AwardType.GAME_MVP).playerId(2L).build();

        assertThatThrownBy(() -> service.create(1L, req, "admin@x.io"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("requires a gameId");

        verify(awardRepository, never()).save(any());
    }

    @Test
    void create_rejects_whenAwardTypeNotSupportedForFormat() {
        TournamentEvent event = newEvent(1L, "7v7"); // SEVEN_V_SEVEN
        Player player = newPlayer(2L, "Alice", null);
        User caller = newCaller("admin@x.io", 7L);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(playerRepository.findById(2L)).thenReturn(Optional.of(player));
        when(userRepository.findByEmail("admin@x.io")).thenReturn(Optional.of(caller));

        CreateAwardRequest req = CreateAwardRequest.builder()
                .awardType(AwardType.GIRLS_FLAG_MVP).playerId(2L).build();

        assertThatThrownBy(() -> service.create(1L, req, "admin@x.io"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not supported for sport format");

        verify(awardRepository, never()).save(any());
    }

    @Test
    void create_translates_uniqueConstraintViolation() {
        TournamentEvent event = newEvent(1L, "7v7");
        Team team = Team.builder().name("Bandits").build();
        team.setId(99L);
        Player player = newPlayer(2L, "Alice", team);
        User caller = newCaller("admin@x.io", 7L);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(playerRepository.findById(2L)).thenReturn(Optional.of(player));
        when(userRepository.findByEmail("admin@x.io")).thenReturn(Optional.of(caller));
        when(awardRepository.save(any(Award.class)))
                .thenThrow(new DataIntegrityViolationException("uq_award_event_type_player_active"));

        CreateAwardRequest req = CreateAwardRequest.builder()
                .awardType(AwardType.EVENT_MVP).playerId(2L).build();

        assertThatThrownBy(() -> service.create(1L, req, "admin@x.io"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already holds award");
    }

    @Test
    void create_writesAuditLog_andReturnsHydratedDTO() {
        TournamentEvent event = newEvent(1L, "7v7");
        Team team = Team.builder().name("Bandits").build();
        team.setId(99L);
        Player player = newPlayer(2L, "Alice", team);
        Game game = Game.builder().event(event).build();
        game.setId(33L);
        User caller = newCaller("admin@x.io", 7L);

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(playerRepository.findById(2L)).thenReturn(Optional.of(player));
        when(userRepository.findByEmail("admin@x.io")).thenReturn(Optional.of(caller));
        when(gameRepository.findById(33L)).thenReturn(Optional.of(game));
        when(awardRepository.save(any(Award.class))).thenAnswer(inv -> {
            Award a = inv.getArgument(0);
            a.setId(500L);
            return a;
        });

        CreateAwardRequest req = CreateAwardRequest.builder()
                .awardType(AwardType.GAME_MVP).playerId(2L).gameId(33L).notes("clutch")
                .build();

        AwardDTO dto = service.create(1L, req, "admin@x.io");

        assertThat(dto.getId()).isEqualTo(500L);
        assertThat(dto.getAwardType()).isEqualTo("GAME_MVP");
        assertThat(dto.getAwardTypeLabel()).isEqualTo("Game MVP");
        assertThat(dto.getPlayerName()).isEqualTo("Alice Player");

        verify(auditService).logAction(
                eq("AWARD"), eq(500L), eq("AWARD_CREATED"),
                eq(7L), any(), anyString());
    }

    @Test
    void revoke_softDeletes_andLogs() {
        TournamentEvent event = newEvent(1L, "7v7");
        Team team = Team.builder().name("Bandits").build();
        team.setId(99L);
        Player player = newPlayer(2L, "Alice", team);
        User caller = newCaller("admin@x.io", 7L);

        Award award = Award.builder()
                .event(event).player(player).team(team)
                .awardType(AwardType.EVENT_MVP).build();
        award.setId(500L);

        when(awardRepository.findById(500L)).thenReturn(Optional.of(award));
        when(userRepository.findByEmail("admin@x.io")).thenReturn(Optional.of(caller));

        service.revoke(1L, 500L, "admin@x.io");

        assertThat(award.getDeletedAt()).isNotNull();
        verify(awardRepository).save(award);
        verify(auditService).logAction(
                eq("AWARD"), eq(500L), eq("AWARD_REVOKED"),
                eq(7L), any(), anyString());
    }

    @Test
    void revoke_rejects_whenAwardNotInThatEvent() {
        TournamentEvent other = newEvent(99L, "7v7");
        Player player = newPlayer(2L, "Alice", null);
        Award award = Award.builder().event(other).player(player)
                .awardType(AwardType.EVENT_MVP).build();
        award.setId(500L);

        when(awardRepository.findById(500L)).thenReturn(Optional.of(award));

        assertThatThrownBy(() -> service.revoke(1L, 500L, "admin@x.io"))
                .hasMessageContaining("not associated with event 1");

        verify(userRepository, never()).findByEmail(anyString());
    }

    @Test
    void listAwardTypes_carriesMetadata() {
        List<AwardTypeDTO> types = service.listAwardTypes();

        assertThat(types).hasSize(AwardType.values().length);
        AwardTypeDTO gameMvp = types.stream()
                .filter(t -> t.getType().equals("GAME_MVP")).findFirst().orElseThrow();
        assertThat(gameMvp.getLabel()).isEqualTo("Game MVP");
        assertThat(gameMvp.isRequiresGame()).isTrue();
        assertThat(gameMvp.getSupportedFormats()).contains("SEVEN_V_SEVEN");

        AwardTypeDTO girls = types.stream()
                .filter(t -> t.getType().equals("GIRLS_FLAG_MVP")).findFirst().orElseThrow();
        assertThat(girls.getSupportedFormats()).containsExactly("FIVE_V_FIVE_GIRLS_FLAG");
    }

    private TournamentEvent newEvent(Long id, String format) {
        TournamentEvent e = TournamentEvent.builder().name("E" + id).format(format).build();
        e.setId(id);
        return e;
    }

    private Player newPlayer(Long id, String first, Team team) {
        Player p = Player.builder().firstName(first).lastName("Player").team(team).build();
        p.setId(id);
        return p;
    }

    private User newCaller(String email, Long id) {
        User u = User.builder().email(email).role(UserRole.ADMIN).build();
        u.setId(id);
        return u;
    }
}
