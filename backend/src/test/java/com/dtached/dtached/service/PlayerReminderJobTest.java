package com.dtached.dtached.service;

import com.dtached.dtached.config.PlayerReminderJob;
import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.TeamStaffRole;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerReminderJobTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private EventRegistrationRepository eventRegistrationRepository;
    @Mock private PlatformSettingRepository settingRepository;
    @Mock private EmailService emailService;
    @Mock private NotificationService notificationService;
    @InjectMocks private PlayerReminderJob job;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(job, "mailEnabled", true);
    }

    @Test
    void shouldSkipWhenFeatureDisabled() {
        when(settingRepository.findById("feature.playerReminders"))
                .thenReturn(Optional.of(PlatformSetting.builder().settingKey("feature.playerReminders").settingValue("false").build()));

        job.sendReminders();

        verify(emailService, never()).sendPlayerReminder(anyString(), anyMap());
        verify(emailService, never()).sendCoachReminder(anyString(), anyMap());
    }

    @Test
    void shouldSkipWhenMailDisabled() {
        ReflectionTestUtils.setField(job, "mailEnabled", false);

        job.sendReminders();

        verify(settingRepository, never()).findById(anyString());
    }

    @Test
    void shouldSendReminderForUnsignedWaiver() {
        enableFeature();
        User user = User.builder().id(1L).email("player@test.com").firstName("Test").build();
        Player player = Player.builder().id(1L).user(user).firstName("Test").lastName("Player")
                .waiverStatus("PENDING").dob("2000-01-01").position("QB").jerseySize("M").gender("Boy").build();

        when(playerRepository.findAllWithUser()).thenReturn(List.of(player));
        when(userRepository.findByRole(UserRole.COACH)).thenReturn(List.of());

        job.sendReminders();

        verify(emailService).sendPlayerReminder(eq("player@test.com"), anyMap());
        verify(notificationService).send(eq(1L), eq("REMINDER"), anyString(), contains("waiver"), anyString());
    }

    @Test
    void shouldSkipPlayersWithEverythingComplete() {
        enableFeature();
        User user = User.builder().id(1L).email("player@test.com").firstName("Test").build();
        Player player = Player.builder().id(1L).user(user).firstName("Test").lastName("Player")
                .waiverStatus("SIGNED").dob("2000-01-01").position("QB").jerseySize("M").gender("Boy").build();

        when(playerRepository.findAllWithUser()).thenReturn(List.of(player));
        when(userRepository.findByRole(UserRole.COACH)).thenReturn(List.of());

        job.sendReminders();

        verify(emailService, never()).sendPlayerReminder(anyString(), anyMap());
    }

    @Test
    void shouldSendCoachReminderForNoEventRegistration() {
        enableFeature();
        when(playerRepository.findAllWithUser()).thenReturn(List.of());

        User coach = User.builder().id(5L).email("coach@test.com").firstName("Coach").lastName("Smith")
                .role(UserRole.COACH).photoUrl("photo.jpg").build();
        Team team = Team.builder().id(1L).name("Lions").build();
        TeamStaff staff = TeamStaff.builder().id(1L).user(coach).team(team).role(TeamStaffRole.HEAD_COACH).build();

        when(userRepository.findByRole(UserRole.COACH)).thenReturn(List.of(coach));
        when(teamStaffRepository.findByUserId(5L)).thenReturn(List.of(staff));
        when(eventRegistrationRepository.findByTeamId(1L)).thenReturn(List.of());
        when(teamDivisionRepository.findByTeamId(1L)).thenReturn(List.of(TeamDivision.builder().id(1L).build()));
        when(playerRepository.findByTeamId(1L)).thenReturn(List.of(Player.builder().id(1L).build()));

        job.sendReminders();

        verify(emailService).sendCoachReminder(eq("coach@test.com"), anyMap());
        verify(notificationService).send(eq(5L), eq("REMINDER"), anyString(), contains("events"), anyString());
    }

    private void enableFeature() {
        when(settingRepository.findById("feature.playerReminders"))
                .thenReturn(Optional.of(PlatformSetting.builder().settingKey("feature.playerReminders").settingValue("true").build()));
    }
}
