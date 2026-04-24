package com.dtached.uniform.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.enums.DesignPath;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformFactoryPdfServiceTest {

    @Mock UniformRequestRepository requestRepo;
    @InjectMocks UniformFactoryPdfService service;

    @Test
    void renderFactoryPdf_returnsValidPdfBytes() {
        UniformRequest req = buildRequest();
        when(requestRepo.findByIdWithRoster(42L)).thenReturn(Optional.of(req));

        byte[] pdf = service.renderFactoryPdf(42L);

        assertThat(pdf).isNotEmpty();
        // PDF magic number — first 5 bytes must be "%PDF-"
        assertThat(pdf[0]).isEqualTo((byte) 0x25);
        assertThat(pdf[1]).isEqualTo((byte) 0x50);
        assertThat(pdf[2]).isEqualTo((byte) 0x44);
        assertThat(pdf[3]).isEqualTo((byte) 0x46);
        assertThat(pdf[4]).isEqualTo((byte) 0x2D);
    }

    @Test
    void renderFactoryPdf_handlesEmptyRosterWithoutCrashing() {
        UniformRequest req = buildRequest();
        req.getRoster().clear();
        when(requestRepo.findByIdWithRoster(42L)).thenReturn(Optional.of(req));

        byte[] pdf = service.renderFactoryPdf(42L);

        assertThat(pdf).isNotEmpty();
        assertThat(pdf[0]).isEqualTo((byte) 0x25); // "%"
    }

    @Test
    void renderFactoryPdf_embedsTeamNameAndRosterRow() throws Exception {
        Team team = Team.builder().id(1L).name("Test Eagles").build();
        User submitter = User.builder().id(5L)
                .firstName("Alice").lastName("Tremblay")
                .email("alice@example.com").build();
        List<UniformRequestRosterItem> roster = new ArrayList<>();
        roster.add(UniformRequestRosterItem.builder()
                .playerName("Alex Smith").jerseyNumber(7).jerseySize("AM").shortsSize("AM").build());
        UniformRequest req = UniformRequest.builder()
                .id(42L)
                .team(team)
                .submittedBy(submitter)
                .status(UniformRequestStatus.PENDING)
                .submittedAt(LocalDateTime.of(2026, 4, 23, 10, 30))
                .firstEventDate(LocalDate.of(2026, 6, 1))
                .neededByDate(LocalDate.of(2026, 5, 25))
                .shippingStreet("123 Rue Ste-Catherine")
                .shippingCity("Montreal")
                .shippingProvince("QC")
                .shippingPostal("H2X 1K9")
                .primaryColor("#FF0000")
                .secondaryColor("#000000")
                .designPath(DesignPath.STANDARD)
                .fontChoice("Varsity")
                .namesOnBack(Boolean.TRUE)
                .roster(roster)
                .build();
        when(requestRepo.findByIdWithRoster(42L)).thenReturn(Optional.of(req));

        byte[] pdf = service.renderFactoryPdf(42L);

        PdfReader reader = new PdfReader(pdf);
        PdfTextExtractor extractor = new PdfTextExtractor(reader);
        StringBuilder extracted = new StringBuilder();
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            extracted.append(extractor.getTextFromPage(page));
        }
        reader.close();
        String text = extracted.toString();

        assertThat(text).contains("Test Eagles");
        assertThat(text).contains("alice@example.com");
        assertThat(text).contains("Alex Smith");
        assertThat(text).contains("7");
    }

    @Test
    void renderFactoryPdf_throwsWhenRequestMissing() {
        when(requestRepo.findByIdWithRoster(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.renderFactoryPdf(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("UniformRequest not found");
    }

    // ────────── helpers ──────────

    private UniformRequest buildRequest() {
        Team team = Team.builder().id(1L).name("Bandits").build();
        User submitter = User.builder().id(5L)
                .firstName("Alice").lastName("Tremblay")
                .email("alice@example.com").build();
        List<UniformRequestRosterItem> roster = new ArrayList<>();
        roster.add(UniformRequestRosterItem.builder()
                .playerName("Bob Roy").jerseyNumber(7).jerseySize("AM").shortsSize("AM").build());
        roster.add(UniformRequestRosterItem.builder()
                .playerName("Chloe, Jr.").jerseyNumber(9).jerseySize("AL").shortsSize("AL").build());
        return UniformRequest.builder()
                .id(42L)
                .team(team)
                .submittedBy(submitter)
                .status(UniformRequestStatus.PENDING)
                .submittedAt(LocalDateTime.of(2026, 4, 23, 10, 30))
                .firstEventDate(LocalDate.of(2026, 6, 1))
                .neededByDate(LocalDate.of(2026, 5, 25))
                .shippingStreet("123 Rue Ste-Catherine")
                .shippingCity("Montreal")
                .shippingProvince("QC")
                .shippingPostal("H2X 1K9")
                .primaryColor("#FF0000")
                .secondaryColor("#000000")
                .designPath(DesignPath.STANDARD)
                .fontChoice("Varsity")
                .namesOnBack(Boolean.TRUE)
                .designNotes("Keep the logo centered.")
                .roster(roster)
                .build();
    }
}
