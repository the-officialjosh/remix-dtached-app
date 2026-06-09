package com.dtached.admin.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.port.EmailAttachment;
import com.dtached.notification.port.EmailLogPort;
import com.dtached.notification.port.EmailPort;
import com.dtached.notification.port.RecipientResolverPort;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerContactSheetServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private RosterMovementRepository rosterMovementRepository;
    @Mock private EmailPort emailPort;
    @Mock private EmailLogPort emailLogPort;
    @Mock private AuditService auditService;
    @Mock private RecipientResolverPort recipientResolverPort;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private UserRepository userRepository;
    // Real CSV builder so the test also exercises the contact-sheet CSV output.
    @Spy private CsvExportService csvExportService = new CsvExportService();

    @InjectMocks private PlayerContactSheetService service;

    @Captor private ArgumentCaptor<List<EmailAttachment>> attachmentsCaptor;

    private static final String ADMIN_EMAIL = "admin@dtached.com";
    private static final String RECIPIENT = "info@dtachedsports.com";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "recipient", RECIPIENT);
        when(recipientResolverPort.resolveUserByEmail(ADMIN_EMAIL))
                .thenReturn(User.builder().id(7L).email(ADMIN_EMAIL).build());
    }

    private List<Player> twoPlayersOneTeam() {
        Team team = Team.builder().id(10L).name("Bandits").build();
        Player onTeam = Player.builder().id(1L)
                .user(User.builder().id(1L).email("p1@example.com").build())
                .team(team).firstName("Alpha").lastName("One")
                .emergencyContact("Mom").emergencyPhone("555-0001")
                .status("ON_TEAM").build();
        Player freeAgent = Player.builder().id(2L)
                .user(User.builder().id(2L).email("p2@example.com").build())
                .firstName("Bravo").lastName("Two").status("FREE_AGENT").build();
        return new ArrayList<>(List.of(onTeam, freeAgent));
    }

    @Test
    void emailContactSheet_players_sendsTwoCsvAttachmentsAndLogsSend() {
        when(playerRepository.findAllForContactSheet()).thenReturn(twoPlayersOneTeam());
        when(rosterMovementRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(
                RosterMovement.builder().playerId(1L).playerName("Alpha One")
                        .teamId(10L).teamName("Bandits").movementType("JOIN").build()));
        when(emailPort.isMailEnabled()).thenReturn(true);
        when(emailPort.sendWithAttachments(eq(RECIPIENT), anyString(), anyString(), any()))
                .thenReturn(true);

        Map<String, Object> result = service.emailContactSheet(ADMIN_EMAIL); // defaults to players

        assertThat(result.get("sent")).isEqualTo(true);
        assertThat(result.get("recipient")).isEqualTo(RECIPIENT);
        assertThat(result.get("segment")).isEqualTo("players");
        assertThat(result.get("count")).isEqualTo(2);

        verify(emailPort).sendWithAttachments(eq(RECIPIENT), anyString(), anyString(),
                attachmentsCaptor.capture());
        List<EmailAttachment> attachments = attachmentsCaptor.getValue();
        assertThat(attachments).hasSize(2);
        assertThat(attachments.get(0).filename()).startsWith("player-contacts-").endsWith(".csv");
        assertThat(attachments.get(1).filename()).startsWith("roster-history-").endsWith(".csv");
        assertThat(new String(attachments.get(0).content()))
                .contains("p1@example.com").contains("555-0001");

        verify(emailLogPort).logEmail(anyString(), eq("players-contact-sheet"), eq(RECIPIENT),
                anyString(), isNull(), anyString(), eq("SENT"), isNull(), eq(7L));
        verify(auditService).logAction(eq("EXPORT"), isNull(), eq("PLAYER_CONTACT_SHEET_EMAIL"),
                eq(7L), isNull(), anyString());
    }

    @Test
    void emailContactSheet_coaches_sendsCoachSheetGroupedByTeam() {
        Team team = Team.builder().id(10L).name("Bandits").build();
        TeamStaff coach = TeamStaff.builder().id(1L)
                .user(User.builder().id(3L).email("coach@example.com").firstName("Cara").lastName("Coach").build())
                .team(team).role(TeamStaffRole.HEAD_COACH).status("ACTIVE").build();
        when(teamStaffRepository.findAllWithUserAndTeam()).thenReturn(new ArrayList<>(List.of(coach)));
        when(emailPort.isMailEnabled()).thenReturn(true);
        when(emailPort.sendWithAttachments(eq(RECIPIENT), anyString(), anyString(), any())).thenReturn(true);

        Map<String, Object> result = service.emailContactSheet(ADMIN_EMAIL, "coaches");

        assertThat(result.get("sent")).isEqualTo(true);
        assertThat(result.get("segment")).isEqualTo("coaches");
        assertThat(result.get("count")).isEqualTo(1);

        verify(emailPort).sendWithAttachments(eq(RECIPIENT), anyString(), anyString(), attachmentsCaptor.capture());
        List<EmailAttachment> attachments = attachmentsCaptor.getValue();
        assertThat(attachments).hasSize(1);
        assertThat(attachments.get(0).filename()).startsWith("coach-contacts-").endsWith(".csv");
        assertThat(new String(attachments.get(0).content()))
                .contains("coach@example.com").contains("HEAD_COACH").contains("Bandits");
        verify(auditService).logAction(eq("EXPORT"), isNull(), eq("COACH_CONTACT_SHEET_EMAIL"),
                eq(7L), isNull(), anyString());
    }

    @Test
    void emailContactSheet_all_sendsPeopleSheetForEveryUser() {
        when(userRepository.findAll()).thenReturn(new ArrayList<>(List.of(
                User.builder().id(1L).email("a@example.com").firstName("Aa").lastName("Aa").role(UserRole.PLAYER).build(),
                User.builder().id(2L).email("c@example.com").firstName("Cc").lastName("Cc").role(UserRole.COACH).build())));
        when(emailPort.isMailEnabled()).thenReturn(true);
        when(emailPort.sendWithAttachments(eq(RECIPIENT), anyString(), anyString(), any())).thenReturn(true);

        Map<String, Object> result = service.emailContactSheet(ADMIN_EMAIL, "all");

        assertThat(result.get("sent")).isEqualTo(true);
        assertThat(result.get("segment")).isEqualTo("all");
        assertThat(result.get("count")).isEqualTo(2);

        verify(emailPort).sendWithAttachments(eq(RECIPIENT), anyString(), anyString(), attachmentsCaptor.capture());
        EmailAttachment csv = attachmentsCaptor.getValue().get(0);
        assertThat(csv.filename()).startsWith("people-contacts-").endsWith(".csv");
        assertThat(new String(csv.content())).contains("a@example.com").contains("c@example.com");
        verify(auditService).logAction(eq("EXPORT"), isNull(), eq("ALL_PEOPLE_CONTACT_SHEET_EMAIL"),
                eq(7L), isNull(), anyString());
    }

    @Test
    void emailContactSheet_whenMailDisabled_doesNotSendOrLog() {
        when(playerRepository.findAllForContactSheet()).thenReturn(twoPlayersOneTeam());
        when(rosterMovementRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(emailPort.isMailEnabled()).thenReturn(false);

        Map<String, Object> result = service.emailContactSheet(ADMIN_EMAIL, "players");

        assertThat(result.get("sent")).isEqualTo(false);
        assertThat(result.get("reason")).isEqualTo("MAIL_DISABLED");
        assertThat(result.get("segment")).isEqualTo("players");
        assertThat(result.get("count")).isEqualTo(2);
        assertThat(result.get("recipient")).isEqualTo(RECIPIENT);
        verify(emailPort, never()).sendWithAttachments(anyString(), anyString(), anyString(), any());
    }
}
