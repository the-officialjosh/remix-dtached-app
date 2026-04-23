# Uniform Request — Exports & Polish Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Close out issue #101 with the ops-facing and UX-polish pieces: factory-ready PDF, roster CSV, admin pending-count badge, coach profile line-item, templates-library seed, admin status-transition controls, and an accessibility pass.

**Architecture:** PDF via [OpenPDF](https://github.com/LibrePDF/OpenPDF) (Apache-2.0, \u2248 1 MB footprint) \u2014 no AWT runtime dependency, ideal for containers. CSV produced with a simple `StreamingResponseBody`. Admin status transitions reuse the Plan-1 `UniformStatusMachine`. Templates are seeded via a Flyway migration + admin-uploaded preview URLs. No new domain concepts.

**Tech Stack:** Java 21, Spring Boot 4, OpenPDF (new), existing Postmark/email, React 19 + Vitest.

**Prerequisites:**
- Plan 1 (backend intake) + Plan 2 (frontend intake) + Plan 3 (quote/payment) all merged.
- A QUOTED + PAID request exists locally for smoke testing.

---

## File Structure

### Create
- `backend/src/main/java/com/dtached/uniform/application/service/UniformFactoryPdfService.java`
- `backend/src/main/java/com/dtached/uniform/application/service/UniformRosterCsvService.java`
- `backend/src/main/java/com/dtached/uniform/application/service/UniformStatusTransitionService.java`
- `backend/src/main/java/com/dtached/uniform/api/controller/UniformExportController.java`
- `backend/src/main/java/com/dtached/uniform/api/dto/request/TransitionStatusRequest.java`
- `backend/src/main/resources/db/migration/V<N+1>__uniform_templates_seed.sql` \u2014 seed 8 standard template rows (preview URLs left nullable for admin upload).
- Tests:
  - `backend/src/test/java/com/dtached/uniform/application/service/UniformFactoryPdfServiceTest.java`
  - `backend/src/test/java/com/dtached/uniform/application/service/UniformRosterCsvServiceTest.java`
  - `backend/src/test/java/com/dtached/uniform/application/service/UniformStatusTransitionServiceTest.java`
- Frontend:
  - `frontend/src/components/admin/uniforms/StatusTransitionPanel.tsx`
  - `frontend/src/components/admin/uniforms/PendingBadge.tsx`
  - `frontend/src/components/coach/uniforms/CoachProfileUniformLine.tsx`
  - `frontend/src/test/components/uniforms/StatusTransitionPanel.test.tsx`

### Modify
- `backend/pom.xml` \u2014 add OpenPDF dependency.
- `backend/src/main/java/com/dtached/uniform/infrastructure/email/UniformEmailListener.java` \u2014 add SHIPPED / DELIVERED / CANCELLED hooks.
- `frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx` \u2014 wire PDF + CSV download buttons + status-transition panel.
- `frontend/src/components/coach/tabs/CoachProfileTab.tsx` \u2014 insert `CoachProfileUniformLine`.
- `frontend/src/components/pages/AdminPage.tsx` \u2014 PendingBadge on the Uniforms nav item.
- `frontend/src/lib/api/uniform.ts` \u2014 download helpers + admin-transition call.
- `frontend/src/lib/translations/uniform.ts` \u2014 export / transition / accessibility strings.

### Reuse
- Existing `downloadFile` helper in `lib/api/client.ts` (if present) or `window.open(presignedUrl)` for server-sent downloads.
- `UniformStatusMachine` from Plan 1.
- `UniformRequestStatusEvent` audit row inserter from Plan 1.

---

## Task 1: Add OpenPDF dependency

**Files:**
- Modify: `backend/pom.xml`

- [ ] **Step 1: Add dependency**

```xml
<!-- pom.xml -->
<dependency>
    <groupId>com.github.librepdf</groupId>
    <artifactId>openpdf</artifactId>
    <version>2.0.3</version>
</dependency>
```

- [ ] **Step 2: Verify build**

Run: `cd backend && ./mvnw -q -DskipTests compile`
Expected: PASS, no new warnings.

- [ ] **Step 3: Commit**

```bash
git add backend/pom.xml
git commit -m "chore(uniform): add OpenPDF 2.0.3 for factory PDFs"
```

---

## Task 2: UniformFactoryPdfService

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/service/UniformFactoryPdfService.java`
- Test: `backend/src/test/java/com/dtached/uniform/application/service/UniformFactoryPdfServiceTest.java`

- [ ] **Step 1: Write failing test**

```java
// UniformFactoryPdfServiceTest.java
package com.dtached.uniform.application.service;

import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.enums.UniformDesignPath;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformFactoryPdfServiceTest {

    @Mock UniformRequestRepository repo;
    @InjectMocks UniformFactoryPdfService pdf;

    @Test
    void generates_pdf_with_team_name_in_bytes() {
        Team team = Team.builder().id(1L).name("Raiders").build();
        UniformRequestRosterItem r = UniformRequestRosterItem.builder()
                .playerName("Alex").jerseyNumber(7).jerseySize("AM").shortsSize("AM").build();
        UniformRequest req = UniformRequest.builder()
                .id(9L).team(team).status(UniformRequestStatus.PAID)
                .designPath(UniformDesignPath.STANDARD)
                .primaryColor("NAVY").secondaryColor("ATHLETIC_GOLD")
                .fontChoice("BLOCK").namesOnBack(true)
                .rosterItems(List.of(r))
                .build();

        when(repo.findByIdWithRosterAndFiles(9L)).thenReturn(Optional.of(req));

        byte[] out = pdf.generate(9L);

        assertThat(out).isNotEmpty();
        assertThat(new String(out).startsWith("%PDF")).isTrue();
    }

    @Test
    void rejects_unknown_id() {
        when(repo.findByIdWithRosterAndFiles(99L)).thenReturn(Optional.empty());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> pdf.generate(99L));
    }
}
```

- [ ] **Step 2: Run — FAIL**

Run: `cd backend && ./mvnw -q -Dtest=UniformFactoryPdfServiceTest test`

- [ ] **Step 3: Implement**

```java
// UniformFactoryPdfService.java
package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;

@Service
@RequiredArgsConstructor
public class UniformFactoryPdfService {

    private final UniformRequestRepository repo;

    public byte[] generate(long requestId) {
        UniformRequest req = repo.findByIdWithRosterAndFiles(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Uniform request not found: " + requestId));

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        Font h1 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
        Font body = FontFactory.getFont(FontFactory.HELVETICA, 10);

        doc.add(new Paragraph("Dtached Uniform Request #" + req.getId(), h1));
        doc.add(new Paragraph("Team: " + req.getTeam().getName(), body));
        doc.add(new Paragraph("Status: " + req.getStatus(), body));
        doc.add(new Paragraph("Design path: " + req.getDesignPath(), body));
        doc.add(new Paragraph("Primary: " + req.getPrimaryColor() + "   Secondary: " + req.getSecondaryColor(), body));
        doc.add(new Paragraph("Font: " + req.getFontChoice() + "   Names on back: " + req.getNamesOnBack(), body));
        doc.add(new Paragraph(" ", body));

        PdfPTable tbl = new PdfPTable(4);
        tbl.addCell("Name");
        tbl.addCell("Number");
        tbl.addCell("Jersey");
        tbl.addCell("Shorts");
        req.getRosterItems().forEach(r -> {
            tbl.addCell(r.getPlayerName() == null ? "" : r.getPlayerName());
            tbl.addCell(r.getJerseyNumber() == null ? "" : r.getJerseyNumber().toString());
            tbl.addCell(r.getJerseySize());
            tbl.addCell(r.getShortsSize());
        });
        doc.add(tbl);

        doc.close();
        return baos.toByteArray();
    }
}
```

- [ ] **Step 4: Re-run test**

Run: `cd backend && ./mvnw -q -Dtest=UniformFactoryPdfServiceTest test`
Expected: PASS (2 tests, byte array starts with `%PDF`).

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/service/UniformFactoryPdfService.java \
        backend/src/test/java/com/dtached/uniform/application/service/UniformFactoryPdfServiceTest.java
git commit -m "feat(uniform-exports): factory PDF generation via OpenPDF"
```

---

## Task 3: UniformRosterCsvService

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/service/UniformRosterCsvService.java`
- Test: `backend/src/test/java/com/dtached/uniform/application/service/UniformRosterCsvServiceTest.java`

- [ ] **Step 1: Write failing test**

```java
// UniformRosterCsvServiceTest.java
package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformRosterCsvServiceTest {

    @Mock UniformRequestRepository repo;
    @InjectMocks UniformRosterCsvService svc;

    @Test
    void emits_header_plus_rows_escaping_commas_and_quotes() {
        UniformRequest req = UniformRequest.builder().id(1L).rosterItems(List.of(
                UniformRequestRosterItem.builder().playerName("Doe, John").jerseyNumber(7).jerseySize("AM").shortsSize("AM").build(),
                UniformRequestRosterItem.builder().playerName("She said \"hi\"").jerseyNumber(null).jerseySize("YL").shortsSize("YL").build()
        )).build();
        when(repo.findByIdWithRosterAndFiles(1L)).thenReturn(Optional.of(req));

        String csv = svc.generate(1L);

        assertThat(csv).startsWith("name,number,jersey_size,shorts_size\n");
        assertThat(csv).contains("\"Doe, John\",7,AM,AM");
        assertThat(csv).contains("\"She said \"\"hi\"\"\",,YL,YL");
    }
}
```

- [ ] **Step 2: Implement**

```java
// UniformRosterCsvService.java
package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UniformRosterCsvService {

    private final UniformRequestRepository repo;

    public String generate(long requestId) {
        UniformRequest req = repo.findByIdWithRosterAndFiles(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Uniform request not found: " + requestId));

        StringBuilder sb = new StringBuilder("name,number,jersey_size,shorts_size\n");
        req.getRosterItems().forEach(r -> {
            sb.append(escape(r.getPlayerName())).append(',');
            sb.append(r.getJerseyNumber() == null ? "" : r.getJerseyNumber()).append(',');
            sb.append(escape(r.getJerseySize())).append(',');
            sb.append(escape(r.getShortsSize())).append('\n');
        });
        return sb.toString();
    }

    private String escape(String s) {
        if (s == null) return "";
        boolean needsQuote = s.contains(",") || s.contains("\"") || s.contains("\n");
        if (!needsQuote) return s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
```

- [ ] **Step 3: Re-run test**

Run: `cd backend && ./mvnw -q -Dtest=UniformRosterCsvServiceTest test`
Expected: PASS.

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/service/UniformRosterCsvService.java \
        backend/src/test/java/com/dtached/uniform/application/service/UniformRosterCsvServiceTest.java
git commit -m "feat(uniform-exports): roster CSV with RFC-4180 quoting"
```

---

## Task 4: UniformExportController

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/api/controller/UniformExportController.java`

- [ ] **Step 1: Implement**

```java
// UniformExportController.java
package com.dtached.uniform.api.controller;

import com.dtached.uniform.application.service.UniformFactoryPdfService;
import com.dtached.uniform.application.service.UniformRosterCsvService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/uniform-requests")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UniformExportController {

    private final UniformFactoryPdfService pdfService;
    private final UniformRosterCsvService csvService;

    @GetMapping(value = "/{id}/factory-pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> factoryPdf(@PathVariable long id) {
        byte[] pdf = pdfService.generate(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"uniform-request-" + id + ".pdf\"")
                .body(pdf);
    }

    @GetMapping(value = "/{id}/roster.csv", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> rosterCsv(@PathVariable long id) {
        String csv = csvService.generate(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"uniform-roster-" + id + ".csv\"")
                .body(csv);
    }
}
```

- [ ] **Step 2: Smoke test**

```bash
cd backend && ./mvnw spring-boot:run
```

```bash
curl -H "Authorization: Bearer $ADMIN_TOKEN" -o /tmp/uniform.pdf http://localhost:8080/api/admin/uniform-requests/9/factory-pdf
file /tmp/uniform.pdf  # \u2192 "PDF document"
curl -H "Authorization: Bearer $ADMIN_TOKEN" http://localhost:8080/api/admin/uniform-requests/9/roster.csv | head -1
# \u2192 "name,number,jersey_size,shorts_size"
```

- [ ] **Step 3: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/api/controller/UniformExportController.java
git commit -m "feat(uniform-exports): admin PDF + CSV download endpoints"
```

---

## Task 5: Admin status-transition service + endpoint

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/service/UniformStatusTransitionService.java`
- Create: `backend/src/main/java/com/dtached/uniform/api/dto/request/TransitionStatusRequest.java`
- Test: `backend/src/test/java/com/dtached/uniform/application/service/UniformStatusTransitionServiceTest.java`
- Modify: an existing admin controller OR extend `UniformExportController` (or create `UniformAdminStatusController`).

- [ ] **Step 1: Write failing test**

```java
// UniformStatusTransitionServiceTest.java
package com.dtached.uniform.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.uniform.domain.UniformStatusMachine;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UniformStatusTransitionServiceTest {

    @Mock UniformRequestRepository repo;
    @Mock UniformRequestStatusEventRepository events;
    @Mock UserService userService;
    UniformStatusMachine machine = new UniformStatusMachine();
    UniformStatusTransitionService svc;

    @org.junit.jupiter.api.BeforeEach
    void init() {
        svc = new UniformStatusTransitionService(repo, events, userService, machine);
    }

    @Test
    void transitions_paid_to_in_production() {
        User admin = User.builder().id(1L).email("a@x.com").build();
        UniformRequest r = UniformRequest.builder().id(9L).status(UniformRequestStatus.PAID).build();
        when(userService.findByEmail("a@x.com")).thenReturn(admin);
        when(repo.findById(9L)).thenReturn(Optional.of(r));
        when(repo.save(r)).thenReturn(r);

        UniformRequest out = svc.transition(9L, UniformRequestStatus.IN_PRODUCTION, "batch 4", "a@x.com");

        assertThat(out.getStatus()).isEqualTo(UniformRequestStatus.IN_PRODUCTION);
        verify(events).save(any());
    }

    @Test
    void illegal_transition_rejected() {
        User admin = User.builder().id(1L).email("a@x.com").build();
        UniformRequest r = UniformRequest.builder().id(9L).status(UniformRequestStatus.PENDING).build();
        when(userService.findByEmail("a@x.com")).thenReturn(admin);
        when(repo.findById(9L)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> svc.transition(9L, UniformRequestStatus.SHIPPED, "", "a@x.com"))
                .isInstanceOf(IllegalStateException.class);
    }
}
```

- [ ] **Step 2: Implement**

```java
// UniformStatusTransitionService.java
package com.dtached.uniform.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.uniform.domain.UniformStatusMachine;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class UniformStatusTransitionService {

    private final UniformRequestRepository repo;
    private final UniformRequestStatusEventRepository events;
    private final UserService userService;
    private final UniformStatusMachine machine;

    @Transactional
    public UniformRequest transition(long requestId, UniformRequestStatus target,
                                      String note, String actorEmail) {
        User admin = userService.findByEmail(actorEmail);
        UniformRequest req = repo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Uniform request not found: " + requestId));

        if (!machine.isAllowed(req.getStatus(), target)) {
            throw new IllegalStateException(
                    "Cannot transition " + req.getStatus() + " \u2192 " + target);
        }

        UniformRequestStatus previous = req.getStatus();
        req.setStatus(target);
        UniformRequest saved = repo.save(req);

        // Best-effort audit (per CLAUDE.md: audit failures never roll back caller)
        try {
            events.save(UniformRequestStatusEvent.builder()
                    .uniformRequest(saved)
                    .fromStatus(previous)
                    .toStatus(target)
                    .changedByUserId(admin.getId())
                    .note(note == null ? "" : note)
                    .createdAt(Instant.now())
                    .build());
        } catch (Exception ex) {
            log.warn("Audit write failed for uniform-request status transition {}", requestId, ex);
        }
        return saved;
    }
}
```

- [ ] **Step 3: Request DTO + controller endpoint**

```java
// TransitionStatusRequest.java
package com.dtached.uniform.api.dto.request;

import com.dtached.uniform.domain.enums.UniformRequestStatus;
import jakarta.validation.constraints.NotNull;

public record TransitionStatusRequest(
        @NotNull UniformRequestStatus targetStatus,
        String note) {}
```

Add to the admin controller (e.g. the one created in Plan 1 at `AdminUniformRequestController`):

```java
@PatchMapping("/{id}/status")
public ResponseEntity<UniformRequestResponse> transition(@PathVariable long id,
                                                           @Valid @RequestBody TransitionStatusRequest req,
                                                           Authentication auth) {
    UniformRequest saved = transitionService.transition(id, req.targetStatus(),
            req.note() == null ? "" : req.note(), auth.getName());
    return ResponseEntity.ok(mapper.toDto(saved));
}
```

- [ ] **Step 4: Email hooks for SHIPPED / DELIVERED / CANCELLED**

```java
// UniformEmailListener.java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
@Async("notificationExecutor")
public void onShipped(UniformRequestShipped evt) { /* ... */ }

@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
@Async("notificationExecutor")
public void onDelivered(UniformRequestDelivered evt) { /* ... */ }

@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
@Async("notificationExecutor")
public void onCancelled(UniformRequestCancelled evt) { /* ... */ }
```

And publish the corresponding events from `UniformStatusTransitionService.transition` based on the target status.

- [ ] **Step 5: Re-run tests**

Run: `cd backend && ./mvnw -q -Dtest=UniformStatusTransitionServiceTest,UniformEmailListenerTest test`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/service/UniformStatusTransitionService.java \
        backend/src/main/java/com/dtached/uniform/api/dto/request/TransitionStatusRequest.java \
        backend/src/main/java/com/dtached/uniform/api/controller/AdminUniformRequestController.java \
        backend/src/main/java/com/dtached/uniform/infrastructure/email/UniformEmailListener.java \
        backend/src/test/java/com/dtached/uniform/application/service/UniformStatusTransitionServiceTest.java
git commit -m "feat(uniform-polish): admin status transitions + SHIPPED/DELIVERED/CANCELLED emails"
```

---

## Task 6: Templates seed migration

**Files:**
- Create: `backend/src/main/resources/db/migration/V<N+1>__uniform_templates_seed.sql`

- [ ] **Step 1: Write migration**

```sql
-- V<N+1>__uniform_templates_seed.sql
INSERT INTO uniform_templates (code, display_name, preview_url, display_order, active)
VALUES
    ('STANDARD_A', 'Standard A', NULL, 1, TRUE),
    ('STANDARD_B', 'Standard B', NULL, 2, TRUE),
    ('STANDARD_C', 'Standard C', NULL, 3, TRUE),
    ('STANDARD_D', 'Standard D', NULL, 4, TRUE),
    ('STANDARD_E', 'Standard E', NULL, 5, TRUE),
    ('STANDARD_F', 'Standard F', NULL, 6, TRUE),
    ('STANDARD_G', 'Standard G', NULL, 7, TRUE),
    ('STANDARD_H', 'Standard H', NULL, 8, TRUE)
ON CONFLICT (code) DO NOTHING;
```

- [ ] **Step 2: Verify**

Run: `cd backend && ./mvnw spring-boot:run`
Check logs for Flyway migration success + query: `SELECT code, display_name FROM uniform_templates ORDER BY display_order;` \u2014 expect 8 rows.

- [ ] **Step 3: Commit**

```bash
git add backend/src/main/resources/db/migration/V*__uniform_templates_seed.sql
git commit -m "chore(uniform-polish): seed 8 standard uniform templates"
```

---

## Task 7: Frontend PendingBadge + coach profile line

**Files:**
- Create: `frontend/src/components/admin/uniforms/PendingBadge.tsx`
- Create: `frontend/src/components/coach/uniforms/CoachProfileUniformLine.tsx`
- Modify: `frontend/src/components/pages/AdminPage.tsx` (sidebar entry)
- Modify: `frontend/src/components/coach/tabs/CoachProfileTab.tsx`
- Modify: `frontend/src/lib/api/uniform.ts` (add `adminPendingCount`)

- [ ] **Step 1: Add API**

```ts
// api/uniform.ts
adminPendingCount: () =>
  request<{ count: number }>('GET', '/admin/uniform-requests/pending-count'),
```

(Backend: add a method `UniformRequestRepository.countByStatus(UniformRequestStatus.PENDING)` and a controller `GET /admin/uniform-requests/pending-count` returning `{ count }`.)

- [ ] **Step 2: Implement PendingBadge**

```tsx
// PendingBadge.tsx
import React, { useEffect, useState } from 'react';
import { api } from '../../../lib/api';

export function PendingBadge() {
  const [count, setCount] = useState(0);
  useEffect(() => {
    api.uniforms.adminPendingCount().then((r) => setCount(r.count)).catch(() => setCount(0));
    const h = setInterval(() => api.uniforms.adminPendingCount().then((r) => setCount(r.count)).catch(() => {}), 60_000);
    return () => clearInterval(h);
  }, []);
  if (count === 0) return null;
  return <span className="ml-2 px-1.5 py-0.5 text-[10px] rounded-full bg-yellow-500 text-black font-bold">{count}</span>;
}
```

- [ ] **Step 3: Wire into sidebar**

```tsx
// AdminPage.tsx — next to the "Uniforms" nav button:
<span>{t('uniform.admin.hub.heading')}</span>
<PendingBadge />
```

- [ ] **Step 4: CoachProfileUniformLine**

```tsx
// CoachProfileUniformLine.tsx
import React, { useEffect, useState } from 'react';
import { Shirt } from 'lucide-react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import type { UniformRequestDto } from '../../../lib/api/uniform';

export function CoachProfileUniformLine({ teamId }: { teamId: number }) {
  const { t } = useLanguage();
  const [req, setReq] = useState<UniformRequestDto | null>(null);

  useEffect(() => { api.uniforms.getMyActive(teamId).then(setReq).catch(() => setReq(null)); }, [teamId]);
  if (!req || (req.status !== 'PAID' && req.status !== 'IN_PRODUCTION' && req.status !== 'SHIPPED' && req.status !== 'DELIVERED')) return null;

  return (
    <div className="flex items-center justify-between p-3 rounded-lg bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50">
      <div className="flex items-center gap-3">
        <Shirt className="w-5 h-5 text-yellow-500" />
        <span className="text-sm">
          {t(`uniform.status.${req.status.toLowerCase()}.title`)}
          {req.quoteAmountCents !== null && (
            <span className="ml-2 text-zinc-400">
              \u00b7 ${(req.quoteAmountCents / 100).toFixed(2)} {req.quoteCurrency}
            </span>
          )}
        </span>
      </div>
      {/* Stripe receipt link wired once Payment.stripeReceiptUrl is plumbed through the DTO */}
    </div>
  );
}
```

Wire it into `CoachProfileTab.tsx` near the payments section.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/components/admin/uniforms/PendingBadge.tsx \
        frontend/src/components/coach/uniforms/CoachProfileUniformLine.tsx \
        frontend/src/components/pages/AdminPage.tsx \
        frontend/src/components/coach/tabs/CoachProfileTab.tsx \
        frontend/src/lib/api/uniform.ts
git commit -m "feat(uniform-polish): admin pending-count badge + coach profile uniform line"
```

---

## Task 8: Admin StatusTransitionPanel + download buttons

**Files:**
- Create: `frontend/src/components/admin/uniforms/StatusTransitionPanel.tsx`
- Modify: `frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx`
- Modify: `frontend/src/lib/api/uniform.ts`

- [ ] **Step 1: Extend API**

```ts
// uniform.ts
adminTransition: (id: number, body: { targetStatus: string; note?: string }) =>
  request<UniformRequestDto>('PATCH', `/admin/uniform-requests/${id}/status`, { body: body as Record<string, unknown> }),
downloadFactoryPdf: (id: number) => window.open(`/api/admin/uniform-requests/${id}/factory-pdf`, '_blank'),
downloadRosterCsv:  (id: number) => window.open(`/api/admin/uniform-requests/${id}/roster.csv`, '_blank'),
```

- [ ] **Step 2: Implement panel**

```tsx
// StatusTransitionPanel.tsx
import React, { useState } from 'react';
import { Download, FileText } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { UniformRequestDto } from '../../../lib/api/uniform';

const NEXT: Record<UniformRequestDto['status'], UniformRequestDto['status'][]> = {
  DRAFT: [], PENDING: ['CANCELLED'], QUOTED: ['CANCELLED'],
  PAID: ['IN_PRODUCTION', 'CANCELLED'],
  IN_PRODUCTION: ['SHIPPED', 'CANCELLED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: [], CANCELLED: [], QUOTE_DECLINED: [],
};

export function StatusTransitionPanel({ request, onChanged }: { request: UniformRequestDto; onChanged: (r: UniformRequestDto) => void }) {
  const { t } = useLanguage();
  const [note, setNote] = useState('');
  const options = NEXT[request.status] ?? [];

  const go = async (next: UniformRequestDto['status']) => {
    const saved = await api.uniforms.adminTransition(request.id, { targetStatus: next, note });
    onChanged(saved);
    setNote('');
  };

  return (
    <div className="space-y-3">
      <div className="flex gap-2">
        <button onClick={() => api.uniforms.downloadFactoryPdf(request.id)}
          className="inline-flex items-center gap-1 px-3 py-1.5 rounded-md border border-zinc-700 text-sm" aria-label="Download factory PDF">
          <FileText className="w-4 h-4" /> PDF
        </button>
        <button onClick={() => api.uniforms.downloadRosterCsv(request.id)}
          className="inline-flex items-center gap-1 px-3 py-1.5 rounded-md border border-zinc-700 text-sm" aria-label="Download roster CSV">
          <Download className="w-4 h-4" /> CSV
        </button>
      </div>

      {options.length > 0 && (
        <div className="space-y-2">
          <input value={note} onChange={(e) => setNote(e.target.value)}
            placeholder="Note (optional)"
            className="w-full bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1 text-sm" />
          <div className="flex flex-wrap gap-2">
            {options.map((next) => (
              <button key={next} onClick={() => go(next)}
                className="px-3 py-1.5 rounded-md bg-yellow-500 text-black text-sm font-bold">
                \u2192 {next.replace('_', ' ')}
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
```

- [ ] **Step 3: Wire into drawer**

```tsx
// UniformRequestDrawer.tsx — status tab:
{tab === 'status' && (
  <div className="space-y-4">
    <QuoteTab request={request} onSaved={onChange} />
    <StatusTransitionPanel request={request} onChanged={onChange} />
  </div>
)}
```

- [ ] **Step 4: Commit**

```bash
git add frontend/src/components/admin/uniforms/StatusTransitionPanel.tsx \
        frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx \
        frontend/src/lib/api/uniform.ts
git commit -m "feat(uniform-polish): admin status transitions + export buttons"
```

---

## Task 9: Accessibility pass + E2E smoke + PR

- [ ] **Step 1: Accessibility audit checklist**

Open each page, run through this manually:
- [ ] Coach wizard: all form fields have `<label>`; every color swatch has `aria-label`; progress bar has `role="progressbar"` + `aria-valuenow` / `aria-valuemax`.
- [ ] Coach status card: status title uses a heading; `aria-live="polite"` wraps the "Awaiting quote \u2192 Quote ready" area so screen readers announce the change.
- [ ] Admin drawer: drawer has `role="dialog"` + `aria-labelledby`; tab list uses `role="tablist"` + each tab `role="tab"` + panel `role="tabpanel"`.
- [ ] All buttons keyboard-reachable (Tab) + activatable (Enter / Space).
- [ ] Color contrast: primary buttons yellow-500 on black \u2014 verify 4.5:1 via browser devtools.
- [ ] Screen-reader announces errors (aria-live="assertive" on error banner).

- [ ] **Step 2: End-to-end smoke**

Follow-the-flow test on a fresh local DB:
1. HEAD_COACH: open `?tab=uniforms` \u2192 empty \u2192 create draft \u2192 walk 4 steps \u2192 submit (PENDING email lands in mailtrap).
2. ADMIN: open `?tab=uniforms` \u2192 see request \u2192 open drawer \u2192 send quote \u2192 QUOTED email lands in mailtrap.
3. COACH: sees quote screen \u2192 click Pay \u2192 Stripe test \u2192 `4242 4242 4242 4242` \u2192 webhook \u2192 request flips to PAID.
4. ADMIN: advance PAID \u2192 IN_PRODUCTION \u2192 SHIPPED \u2192 DELIVERED, verifying email sent per step + audit row persisted.
5. ADMIN: download PDF + CSV \u2014 open PDF (shows team, roster); open CSV in Numbers/Excel (rows match roster exactly, including commas in names).
6. COACH profile: Uniforms line-item visible with paid amount.

- [ ] **Step 3: Close issue & push**

```bash
git push -u origin feat/101-uniform-request-exports-polish
gh pr create --title "feat(uniform): factory PDF + CSV + admin status controls + polish (#101)" --body "$(cat <<'EOF'
## Summary
- Factory PDF (OpenPDF) + roster CSV
- Admin status transitions (PAID \u2192 IN_PRODUCTION \u2192 SHIPPED \u2192 DELIVERED / CANCELLED)
- Pending-count badge in admin nav
- Coach profile Uniforms line
- 8 standard uniform templates seeded
- Accessibility pass

## Test plan
- [ ] Backend unit: PDF + CSV + transition service tests pass
- [ ] Backend smoke: download endpoints return correct content types
- [ ] Frontend: admin panel triggers PDF / CSV downloads
- [ ] Full flow: draft \u2192 submit \u2192 quote \u2192 pay \u2192 walk to delivered

Closes #101.
EOF
)"
```

---

## Verification plan

1. Backend unit: `./mvnw -q -Dtest=UniformFactoryPdfServiceTest,UniformRosterCsvServiceTest,UniformStatusTransitionServiceTest test`
2. PDF/CSV download endpoints return the correct `Content-Type` and `Content-Disposition: attachment`.
3. Admin hub shows pending-count badge that drops to zero when the last PENDING is quoted.
4. Audit rows for every status transition persist (inspect `uniform_request_status_events`).
5. Full-flow smoke (Task 9 Step 2) succeeds end-to-end.

---

## Self-review checklist

- [ ] OpenPDF pinned to a specific version (not `LATEST`).
- [ ] CSV uses RFC-4180 quoting (double-quote escaping).
- [ ] PDF opens in Preview and Adobe Reader (test both).
- [ ] `Content-Disposition: attachment` forces download (browsers don't inline-open).
- [ ] Status-transition endpoint rejects illegal moves with HTTP 409 (not 500).
- [ ] Pending-count badge polls at 60s interval (not faster).
- [ ] Coach profile line only renders for PAID+ statuses (not DRAFT / PENDING / QUOTED / CANCELLED).
- [ ] All new strings through `t()`; `hardcodedStrings` test still passes.
