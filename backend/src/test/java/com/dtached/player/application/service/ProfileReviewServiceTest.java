package com.dtached.player.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.ProfileReview;
import com.dtached.player.domain.enums.ProfileReviewStatus;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.player.infrastructure.repository.ProfileReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileReviewServiceTest {

    @Mock private ProfileReviewRepository reviewRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserService userService;
    @Mock private AuditService auditService;

    @InjectMocks private ProfileReviewService service;

    private Player player;
    private User admin;

    @BeforeEach
    void setUp() {
        player = Player.builder()
                .id(42L)
                .firstName("Jane")
                .lastName("Doe")
                .isPublic(true)
                .build();
        admin = User.builder().id(7L).email("admin@test.com").build();
    }

    @Test
    void submitForReview_createsPendingRowAndUnpublishes() {
        when(playerRepository.findById(42L)).thenReturn(Optional.of(player));
        when(reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(42L))
                .thenReturn(Optional.empty());
        when(reviewRepository.save(any(ProfileReview.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProfileReview saved = service.submitForReview(42L);

        assertThat(saved.getStatus()).isEqualTo(ProfileReviewStatus.PENDING);
        assertThat(player.getIsPublic()).isFalse();
    }

    @Test
    void submitForReview_returnsExistingPendingRowInsteadOfDuplicating() {
        ProfileReview existing = ProfileReview.builder()
                .id(99L).player(player)
                .status(ProfileReviewStatus.PENDING)
                .build();
        when(playerRepository.findById(42L)).thenReturn(Optional.of(player));
        when(reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(42L))
                .thenReturn(Optional.of(existing));

        ProfileReview result = service.submitForReview(42L);

        assertThat(result).isSameAs(existing);
        assertThat(player.getIsPublic()).isFalse();
    }

    @Test
    void approve_setsApprovedAndPublishes() {
        ProfileReview pending = ProfileReview.builder()
                .id(1L).player(player).status(ProfileReviewStatus.PENDING).build();
        when(reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(42L))
                .thenReturn(Optional.of(pending));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin);
        when(reviewRepository.save(any(ProfileReview.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProfileReview saved = service.approve(42L, "admin@test.com");

        assertThat(saved.getStatus()).isEqualTo(ProfileReviewStatus.APPROVED);
        assertThat(saved.getReviewedBy()).isEqualTo(admin);
        assertThat(saved.getReviewedAt()).isNotNull();
        assertThat(player.getIsPublic()).isTrue();
    }

    @Test
    void reject_setsRejectedReasonAndUnpublishes() {
        player.setIsPublic(true);
        ProfileReview pending = ProfileReview.builder()
                .id(1L).player(player).status(ProfileReviewStatus.PENDING).build();
        when(reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(42L))
                .thenReturn(Optional.of(pending));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin);
        when(reviewRepository.save(any(ProfileReview.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProfileReview saved = service.reject(42L, "admin@test.com", "external links");

        assertThat(saved.getStatus()).isEqualTo(ProfileReviewStatus.REJECTED);
        assertThat(saved.getReason()).isEqualTo("external links");
        assertThat(player.getIsPublic()).isFalse();
    }

    @Test
    void requestChanges_setsChangesRequestedAndUnpublishes() {
        player.setIsPublic(true);
        ProfileReview pending = ProfileReview.builder()
                .id(1L).player(player).status(ProfileReviewStatus.PENDING).build();
        when(reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(42L))
                .thenReturn(Optional.of(pending));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin);
        when(reviewRepository.save(any(ProfileReview.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProfileReview saved = service.requestChanges(42L, "admin@test.com", "fix dates");

        assertThat(saved.getStatus()).isEqualTo(ProfileReviewStatus.CHANGES_REQUESTED);
        assertThat(saved.getReason()).isEqualTo("fix dates");
        assertThat(player.getIsPublic()).isFalse();
    }

    @Test
    void reject_blankReasonThrows() {
        assertThatThrownBy(() -> service.reject(42L, "admin@test.com", " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void approve_capturesAdminAndAuditAction() {
        ProfileReview pending = ProfileReview.builder()
                .id(1L).player(player).status(ProfileReviewStatus.PENDING).build();
        when(reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(42L))
                .thenReturn(Optional.of(pending));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin);
        when(reviewRepository.save(any(ProfileReview.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        service.approve(42L, "admin@test.com");

        ArgumentCaptor<String> action = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(auditService).logAction(
                org.mockito.Mockito.eq("PROFILE_REVIEW"),
                org.mockito.Mockito.any(),
                action.capture(),
                org.mockito.Mockito.eq(7L),
                org.mockito.Mockito.any(),
                org.mockito.Mockito.anyString());
        assertThat(action.getValue()).isEqualTo("APPROVE");
    }
}
