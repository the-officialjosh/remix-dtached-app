package com.dtached.uniform.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.entity.UniformTemplate;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Renders a one-page A4 factory-order PDF for a {@link UniformRequest}. The
 * document is plain typography (no swatches, no logos) — the goal is to
 * give the Vietnam-side factory a single paper-quality artefact listing the
 * shipping address, design choices, and the locked roster snapshot.
 *
 * <p>Uses OpenPDF ({@code com.lowagie.text.*}) — Apache-2 fork of iText 4.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class UniformFactoryPdfService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final UniformRequestRepository requestRepo;

    /**
     * Render the factory PDF for a single request. Marked
     * {@code @Transactional(readOnly = true)} so the Hibernate session stays
     * open for the duration of rendering — both the roster (via the JOIN FETCH
     * query) and the lazy {@code submittedBy} / {@code uniformTemplate}
     * associations can be safely touched.
     *
     * @throws EntityNotFoundException if no request matches {@code requestId}
     */
    @Transactional(readOnly = true)
    public byte[] renderFactoryPdf(Long requestId) {
        log.debug("Rendering factory PDF for request {}", requestId);
        UniformRequest req = requestRepo.findByIdWithRoster(requestId)
                .orElseThrow(() -> new EntityNotFoundException("UniformRequest not found: " + requestId));

        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 48, 36);
        PdfWriter.getInstance(doc, buf);
        doc.open();
        try {
            writeTitle(doc, req);
            writeTeamAndContact(doc, req);
            writeDates(doc, req);
            writeShipping(doc, req);
            writeColors(doc, req);
            writeDesign(doc, req);
            writeDesignNotes(doc, req);
            writeRoster(doc, req);
        } finally {
            doc.close();
        }
        return buf.toByteArray();
    }

    // ────────── sections ──────────

    private void writeTitle(Document doc, UniformRequest req) {
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.BLACK);
        Paragraph title = new Paragraph("Dtached — Factory Order #" + req.getId(), titleFont);
        title.setSpacingAfter(12);
        doc.add(title);
    }

    private void writeTeamAndContact(Document doc, UniformRequest req) {
        sectionHeader(doc, "Team & submitter");
        line(doc, "Team", req.getTeam() == null ? "" : nullToEmpty(req.getTeam().getName()));
        User u = req.getSubmittedBy();
        if (u != null) {
            String name = (nullToEmpty(u.getFirstName()) + " " + nullToEmpty(u.getLastName())).trim();
            line(doc, "Submitter", name);
            line(doc, "Email", nullToEmpty(u.getEmail()));
        }
        spacing(doc);
    }

    private void writeDates(Document doc, UniformRequest req) {
        sectionHeader(doc, "Dates");
        line(doc, "Submitted",
                req.getSubmittedAt() == null ? "—" : req.getSubmittedAt().toLocalDate().format(DATE_FMT));
        line(doc, "First event",
                req.getFirstEventDate() == null ? "—" : req.getFirstEventDate().format(DATE_FMT));
        line(doc, "Needed by",
                req.getNeededByDate() == null ? "—" : req.getNeededByDate().format(DATE_FMT));
        spacing(doc);
    }

    private void writeShipping(Document doc, UniformRequest req) {
        sectionHeader(doc, "Shipping address");
        line(doc, "Street", nullToEmpty(req.getShippingStreet()));
        if (req.getShippingApt() != null && !req.getShippingApt().isBlank()) {
            line(doc, "Apt / unit", req.getShippingApt());
        }
        line(doc, "City", nullToEmpty(req.getShippingCity()));
        line(doc, "Province", nullToEmpty(req.getShippingProvince()));
        line(doc, "Postal code", nullToEmpty(req.getShippingPostal()));
        spacing(doc);
    }

    private void writeColors(Document doc, UniformRequest req) {
        sectionHeader(doc, "Colors");
        line(doc, "Primary", nullToEmpty(req.getPrimaryColor()));
        line(doc, "Secondary", nullToEmpty(req.getSecondaryColor()));
        spacing(doc);
    }

    private void writeDesign(Document doc, UniformRequest req) {
        sectionHeader(doc, "Design");
        line(doc, "Design path", req.getDesignPath() == null ? "—" : req.getDesignPath().name());
        UniformTemplate tpl = req.getUniformTemplate();
        if (tpl != null) {
            line(doc, "Template", nullToEmpty(tpl.getCode()));
        }
        line(doc, "Font", nullToEmpty(req.getFontChoice()));
        line(doc, "Names on back", Boolean.TRUE.equals(req.getNamesOnBack()) ? "yes" : "no");
        spacing(doc);
    }

    private void writeDesignNotes(Document doc, UniformRequest req) {
        if (req.getDesignNotes() == null || req.getDesignNotes().isBlank()) return;
        sectionHeader(doc, "Design notes");
        Paragraph p = new Paragraph(req.getDesignNotes(),
                FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK));
        p.setSpacingAfter(8);
        doc.add(p);
    }

    private void writeRoster(Document doc, UniformRequest req) {
        sectionHeader(doc, "Roster");
        List<UniformRequestRosterItem> roster = req.getRoster();
        if (roster == null || roster.isEmpty()) {
            Paragraph empty = new Paragraph("(no roster items)",
                    FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 10, Color.DARK_GRAY));
            doc.add(empty);
            return;
        }
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        try {
            table.setWidths(new float[] {4f, 1.2f, 1.4f, 1.4f});
        } catch (DocumentException e) {
            // Widths array length matches the column count (4) so this is a
            // programmer bug, not a runtime recoverable case.
            throw new IllegalStateException("Failed to set PDF table column widths", e);
        }
        headerCell(table, "Name");
        headerCell(table, "Number");
        headerCell(table, "Jersey size");
        headerCell(table, "Shorts size");
        Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
        for (UniformRequestRosterItem r : roster) {
            table.addCell(new Phrase(nullToEmpty(r.getPlayerName()), bodyFont));
            table.addCell(new Phrase(r.getJerseyNumber() == null ? "" : String.valueOf(r.getJerseyNumber()), bodyFont));
            table.addCell(new Phrase(nullToEmpty(r.getJerseySize()), bodyFont));
            table.addCell(new Phrase(nullToEmpty(r.getShortsSize()), bodyFont));
        }
        doc.add(table);
    }

    // ────────── helpers ──────────

    private static void sectionHeader(Document doc, String text) {
        Font f = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.BLACK);
        Paragraph p = new Paragraph(text, f);
        p.setSpacingBefore(6);
        p.setSpacingAfter(4);
        doc.add(p);
    }

    private static void line(Document doc, String label, String value) {
        Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.DARK_GRAY);
        Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
        Paragraph p = new Paragraph();
        p.add(new Phrase(label + ": ", labelFont));
        p.add(new Phrase(value == null ? "" : value, valueFont));
        doc.add(p);
    }

    private static void spacing(Document doc) {
        Paragraph gap = new Paragraph(" ");
        gap.setSpacingAfter(4);
        doc.add(gap);
    }

    private static void headerCell(PdfPTable table, String text) {
        Font f = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
        PdfPCell cell = new PdfPCell(new Phrase(text, f));
        cell.setBackgroundColor(Color.DARK_GRAY);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        cell.setPadding(4);
        table.addCell(cell);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
