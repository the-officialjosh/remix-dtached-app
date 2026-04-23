# Uniform Request — Backend Intake Pipeline Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship the backend half of the uniform request intake flow — a coach can create/save/submit a draft via REST API, admin can list/view submissions, and email fires on submission. No quote, no payment, no PDF/CSV (those land in plans 3 & 4).

**Architecture:** New `com.dtached.uniform` bounded context mirroring existing module layout. Reuses existing `StorageService` (extended), `EmailService` + `@TransactionalEventListener(AFTER_COMMIT)` pattern, `SoftDeletableEntity` base, and `AuditService` audit-trail pattern. Status machine is a plain Java class; payment columns are present on `uniform_requests` but unused until Plan 3.

**Tech Stack:** Java 21, Spring Boot 4, JPA/Hibernate, PostgreSQL, Flyway, MapStruct, Lombok, JUnit 5, Mockito, AssertJ.

**Spec:** [docs/superpowers/specs/2026-04-23-uniform-request-system.md](../specs/2026-04-23-uniform-request-system.md)

**Issue:** [#101](https://github.com/the-officialjosh/remix-dtached-app/issues/101)

**Branch:** `feat/101a-uniform-request-backend-intake`

---

## Conventions reused from this codebase

- Entities extend `com.dtached.shared.domain.entity.SoftDeletableEntity` (for soft delete) or `BaseEntity` (id + timestamps only). See [Team.java](../../../backend/src/main/java/com/dtached/team/domain/entity/Team.java) and [TeamRequest.java](../../../backend/src/main/java/com/dtached/team/domain/entity/TeamRequest.java).
- `@DataJpaTest` for every custom `@Query`. Canonical example: [EventRegistrationRepositoryTest.java](../../../backend/src/test/java/com/dtached/registration/infrastructure/repository/EventRegistrationRepositoryTest.java) — uses `@TestPropertySource` to disable Flyway, `TestEntityManager` to seed, `Hibernate.isInitialized` to assert JOIN FETCH.
- MapStruct: `@Mapper(componentModel = "spring")`. Example: [TeamInviteMapper.java](../../../backend/src/main/java/com/dtached/team/infrastructure/mapper/TeamInviteMapper.java).
- Controllers: `@RestController` + `@RequestMapping` + class-level `@PreAuthorize`. Example: [AdminPlayerController.java](../../../backend/src/main/java/com/dtached/admin/api/controller/AdminPlayerController.java).
- Email listeners: `@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Async("notificationExecutor")` + `@Retry(maxAttempts = 3, delay = 2000)`. Reference: `com.dtached.notification.application.listener.TeamEmailListener`.
- Flyway migrations are PostgreSQL-only — use `@DataJpaTest` with `spring.flyway.enabled=false` and `ddl-auto=create-drop` so Hibernate builds the schema against H2.

---

## File structure

### Create
```
backend/src/main/resources/db/migration/
  V78__uniform_request_tables.sql

backend/src/main/java/com/dtached/uniform/
  domain/
    enums/
      UniformRequestStatus.java        # DRAFT/PENDING/QUOTED/PAID/IN_PRODUCTION/SHIPPED/DELIVERED/CANCELLED/QUOTE_DECLINED
      DesignPath.java                  # STANDARD/CUSTOM
      UniformFileKind.java             # LOGO/DESIGN_REFERENCE
    entity/
      UniformRequest.java
      UniformRequestFile.java
      UniformRequestRosterItem.java
      UniformRequestStatusEvent.java
      UniformTemplate.java
    event/
      UniformRequestSubmitted.java
  infrastructure/
    repository/
      UniformRequestRepository.java
      UniformRequestFileRepository.java
      UniformRequestRosterItemRepository.java
      UniformRequestStatusEventRepository.java
      UniformTemplateRepository.java
    email/
      UniformEmailListener.java
  application/
    service/
      UniformTimelineService.java
      UniformStatusMachine.java
      UniformRosterSnapshotService.java
      UniformRequestService.java
  api/
    dto/
      request/
        SaveUniformDraftRequest.java
        RosterItemDto.java
      response/
        UniformRequestResponse.java
        UniformTemplateResponse.java
    mapper/
      UniformRequestMapper.java
    controller/
      CoachUniformRequestController.java
      AdminUniformRequestController.java

backend/src/test/java/com/dtached/uniform/
  infrastructure/repository/
    UniformRequestRepositoryTest.java
    UniformTemplateRepositoryTest.java
  application/service/
    UniformTimelineServiceTest.java
    UniformStatusMachineTest.java
    UniformRosterSnapshotServiceTest.java
    UniformRequestServiceTest.java
  api/controller/
    CoachUniformRequestControllerTest.java
    AdminUniformRequestControllerTest.java
  infrastructure/email/
    UniformEmailListenerTest.java
```

### Modify
- `backend/src/main/java/com/dtached/team/domain/entity/Team.java` — add `primary_color`, `secondary_color` columns.
- `backend/src/main/java/com/dtached/media/application/service/StorageService.java` — add a second MIME/size profile for design uploads (PDF/SVG/AI/PSD, 50 MB).

---

## Task 1: Flyway migration — new tables + Team color columns

**Files:**
- Create: `backend/src/main/resources/db/migration/V78__uniform_request_tables.sql`

- [ ] **Step 1: Write the migration**

```sql
-- V78: Uniform request intake — issue #101

-- Team branding columns (coach can override per-request without mutating these)
ALTER TABLE teams ADD COLUMN IF NOT EXISTS primary_color VARCHAR(32);
ALTER TABLE teams ADD COLUMN IF NOT EXISTS secondary_color VARCHAR(32);

CREATE TABLE IF NOT EXISTS uniform_templates (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(40)  NOT NULL UNIQUE,
    display_name    VARCHAR(120) NOT NULL,
    preview_url     TEXT,
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Seed 8 empty Dtached templates (preview URLs will be filled in post-deploy).
INSERT INTO uniform_templates (code, display_name, display_order, active) VALUES
    ('STANDARD_A', 'Standard A', 1, FALSE),
    ('STANDARD_B', 'Standard B', 2, FALSE),
    ('STANDARD_C', 'Standard C', 3, FALSE),
    ('STANDARD_D', 'Standard D', 4, FALSE),
    ('STANDARD_E', 'Standard E', 5, FALSE),
    ('STANDARD_F', 'Standard F', 6, FALSE),
    ('STANDARD_G', 'Standard G', 7, FALSE),
    ('STANDARD_H', 'Standard H', 8, FALSE)
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS uniform_requests (
    id                    BIGSERIAL PRIMARY KEY,
    team_id               BIGINT    NOT NULL REFERENCES teams(id),
    submitted_by_user_id  BIGINT             REFERENCES users(id),
    status                VARCHAR(30) NOT NULL DEFAULT 'DRAFT',

    needed_by_date        DATE,
    first_event_date      DATE,

    shipping_street       VARCHAR(200),
    shipping_apt          VARCHAR(80),
    shipping_city         VARCHAR(120),
    shipping_province     VARCHAR(60),
    shipping_postal       VARCHAR(20),

    design_path           VARCHAR(20),
    uniform_template_id   BIGINT    REFERENCES uniform_templates(id),

    primary_color         VARCHAR(32),
    secondary_color       VARCHAR(32),
    logo_override_url     TEXT,

    font_choice           VARCHAR(40),
    names_on_back         BOOLEAN   NOT NULL DEFAULT FALSE,
    design_notes          TEXT,

    -- quote + payment columns present now, populated in Plan 3
    quote_amount_cents    INTEGER,
    quote_currency        VARCHAR(3) NOT NULL DEFAULT 'CAD',
    quote_notes           TEXT,
    quoted_at             TIMESTAMP,
    quoted_by_user_id     BIGINT    REFERENCES users(id),
    payment_id            BIGINT    REFERENCES payments(id),

    created_at            TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP NOT NULL DEFAULT NOW(),
    submitted_at          TIMESTAMP,
    deleted_at            TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_uniform_requests_team_status
    ON uniform_requests(team_id, status) WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_uniform_requests_status
    ON uniform_requests(status) WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS uniform_request_files (
    id                  BIGSERIAL PRIMARY KEY,
    uniform_request_id  BIGINT NOT NULL REFERENCES uniform_requests(id) ON DELETE CASCADE,
    kind                VARCHAR(30)  NOT NULL,
    storage_key         VARCHAR(500) NOT NULL,
    original_filename   VARCHAR(255) NOT NULL,
    size_bytes          BIGINT       NOT NULL,
    mime_type           VARCHAR(120) NOT NULL,
    uploaded_at         TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_uniform_request_files_request
    ON uniform_request_files(uniform_request_id);

CREATE TABLE IF NOT EXISTS uniform_request_roster_items (
    id                  BIGSERIAL PRIMARY KEY,
    uniform_request_id  BIGINT NOT NULL REFERENCES uniform_requests(id) ON DELETE CASCADE,
    player_id           BIGINT REFERENCES players(id),
    player_name         VARCHAR(160) NOT NULL,
    jersey_number       INTEGER,
    jersey_size         VARCHAR(10),
    shorts_size         VARCHAR(10),
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_uniform_roster_request
    ON uniform_request_roster_items(uniform_request_id);

CREATE TABLE IF NOT EXISTS uniform_request_status_events (
    id                  BIGSERIAL PRIMARY KEY,
    uniform_request_id  BIGINT NOT NULL REFERENCES uniform_requests(id) ON DELETE CASCADE,
    from_status         VARCHAR(30),
    to_status           VARCHAR(30)  NOT NULL,
    changed_by_user_id  BIGINT REFERENCES users(id),
    note                TEXT,
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_uniform_status_events_request
    ON uniform_request_status_events(uniform_request_id);
```

- [ ] **Step 2: Verify migration syntax by running the backend**

```bash
cd backend && ./mvnw spring-boot:run
```

Expected: log line `o.f.c.i.c.DbMigrate : Successfully applied 1 migration to schema "public", now at version v78 (execution time ...)`. Ctrl-C after migration applies.

- [ ] **Step 3: Verify tables exist**

```bash
psql "$DATABASE_URL" -c "\dt uniform_*" -c "\d uniform_requests"
```

Expected: five `uniform_*` tables listed; `uniform_requests` shows all columns including `quote_amount_cents`, `payment_id`, `deleted_at`.

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/resources/db/migration/V78__uniform_request_tables.sql
git commit -m "feat(uniform): add V78 migration for uniform request tables

Adds uniform_requests, uniform_request_files, uniform_request_roster_items,
uniform_request_status_events, uniform_templates (with 8 seed rows, inactive).
Adds primary_color and secondary_color columns to teams.

Refs #101"
```

---

## Task 2: Team entity — primary_color + secondary_color fields

**Files:**
- Modify: `backend/src/main/java/com/dtached/team/domain/entity/Team.java`

- [ ] **Step 1: Add the two fields**

Locate the existing field block around `bannerUrl` (line ~59–60). Add immediately after:

```java
    @Column(name = "primary_color")
    private String primaryColor;

    @Column(name = "secondary_color")
    private String secondaryColor;
```

- [ ] **Step 2: Compile**

```bash
cd backend && ./mvnw compile
```

Expected: BUILD SUCCESS.

- [ ] **Step 3: Commit**

```bash
git add backend/src/main/java/com/dtached/team/domain/entity/Team.java
git commit -m "feat(team): expose primaryColor/secondaryColor on Team entity

Refs #101"
```

---

## Task 3: Enums — UniformRequestStatus, DesignPath, UniformFileKind

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/domain/enums/UniformRequestStatus.java`
- Create: `backend/src/main/java/com/dtached/uniform/domain/enums/DesignPath.java`
- Create: `backend/src/main/java/com/dtached/uniform/domain/enums/UniformFileKind.java`

- [ ] **Step 1: Write UniformRequestStatus.java**

```java
package com.dtached.uniform.domain.enums;

public enum UniformRequestStatus {
    DRAFT,
    PENDING,
    QUOTED,
    QUOTE_DECLINED,
    PAID,
    IN_PRODUCTION,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    public boolean isTerminal() {
        return this == DELIVERED || this == CANCELLED;
    }

    public boolean isDraftish() {
        return this == DRAFT;
    }

    public boolean isAdminAdvanceable() {
        return this == PAID || this == IN_PRODUCTION || this == SHIPPED;
    }
}
```

- [ ] **Step 2: Write DesignPath.java**

```java
package com.dtached.uniform.domain.enums;

public enum DesignPath {
    STANDARD,
    CUSTOM
}
```

- [ ] **Step 3: Write UniformFileKind.java**

```java
package com.dtached.uniform.domain.enums;

public enum UniformFileKind {
    LOGO,
    DESIGN_REFERENCE
}
```

- [ ] **Step 4: Compile**

```bash
cd backend && ./mvnw compile
```

Expected: BUILD SUCCESS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/domain/enums/
git commit -m "feat(uniform): add status, design path, and file kind enums

Refs #101"
```

---

## Task 4: UniformTemplate entity + repo + @DataJpaTest

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/domain/entity/UniformTemplate.java`
- Create: `backend/src/main/java/com/dtached/uniform/infrastructure/repository/UniformTemplateRepository.java`
- Create: `backend/src/test/java/com/dtached/uniform/infrastructure/repository/UniformTemplateRepositoryTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UniformTemplateRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private UniformTemplateRepository repository;

    @Test
    void findByActiveTrueOrderByDisplayOrderAsc_returnsOnlyActiveSortedByOrder() {
        em.persist(UniformTemplate.builder()
                .code("STANDARD_A").displayName("A").displayOrder(1).active(true).build());
        em.persist(UniformTemplate.builder()
                .code("STANDARD_B").displayName("B").displayOrder(2).active(false).build());
        em.persist(UniformTemplate.builder()
                .code("STANDARD_C").displayName("C").displayOrder(3).active(true).build());
        em.flush();
        em.clear();

        List<UniformTemplate> result = repository.findByActiveTrueOrderByDisplayOrderAsc();

        assertThat(result).extracting(UniformTemplate::getCode)
                .containsExactly("STANDARD_A", "STANDARD_C");
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
cd backend && ./mvnw test -Dtest=UniformTemplateRepositoryTest
```

Expected: FAIL — `UniformTemplate` and `UniformTemplateRepository` do not exist.

- [ ] **Step 3: Write UniformTemplate entity**

```java
package com.dtached.uniform.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "uniform_templates")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class UniformTemplate extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String code;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(name = "preview_url")
    private String previewUrl;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = Boolean.TRUE;
}
```

- [ ] **Step 4: Write repository**

```java
package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UniformTemplateRepository extends JpaRepository<UniformTemplate, Long> {
    List<UniformTemplate> findByActiveTrueOrderByDisplayOrderAsc();
    Optional<UniformTemplate> findByCode(String code);
}
```

- [ ] **Step 5: Run test to verify it passes**

```bash
cd backend && ./mvnw test -Dtest=UniformTemplateRepositoryTest
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/domain/entity/UniformTemplate.java \
        backend/src/main/java/com/dtached/uniform/infrastructure/repository/UniformTemplateRepository.java \
        backend/src/test/java/com/dtached/uniform/infrastructure/repository/UniformTemplateRepositoryTest.java
git commit -m "feat(uniform): add UniformTemplate entity + repository

Refs #101"
```

---

## Task 5: UniformRequest entity + child entities + repositories

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/domain/entity/UniformRequest.java`
- Create: `backend/src/main/java/com/dtached/uniform/domain/entity/UniformRequestFile.java`
- Create: `backend/src/main/java/com/dtached/uniform/domain/entity/UniformRequestRosterItem.java`
- Create: `backend/src/main/java/com/dtached/uniform/domain/entity/UniformRequestStatusEvent.java`
- Create: `backend/src/main/java/com/dtached/uniform/infrastructure/repository/UniformRequestRepository.java`
- Create: `backend/src/main/java/com/dtached/uniform/infrastructure/repository/UniformRequestFileRepository.java`
- Create: `backend/src/main/java/com/dtached/uniform/infrastructure/repository/UniformRequestRosterItemRepository.java`
- Create: `backend/src/main/java/com/dtached/uniform/infrastructure/repository/UniformRequestStatusEventRepository.java`
- Create: `backend/src/test/java/com/dtached/uniform/infrastructure/repository/UniformRequestRepositoryTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.dtached.uniform.infrastructure.repository;

import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UniformRequestRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private UniformRequestRepository repository;

    @Test
    void findByIdWithRoster_hydratesRosterCollection() {
        Team team = em.persist(Team.builder().name("Bandits").build());
        UniformRequest req = UniformRequest.builder()
                .team(team)
                .status(UniformRequestStatus.DRAFT)
                .build();
        req.getRoster().add(UniformRequestRosterItem.builder()
                .uniformRequest(req).playerName("Alice").jerseyNumber(7)
                .jerseySize("AM").shortsSize("AM").build());
        req.getRoster().add(UniformRequestRosterItem.builder()
                .uniformRequest(req).playerName("Bob").jerseyNumber(9)
                .jerseySize("AL").shortsSize("AL").build());
        em.persist(req);
        em.flush();
        em.clear();

        UniformRequest found = repository.findByIdWithRoster(req.getId()).orElseThrow();

        assertThat(Hibernate.isInitialized(found.getRoster()))
                .as("roster must be JOIN FETCHed").isTrue();
        assertThat(found.getRoster()).extracting(UniformRequestRosterItem::getPlayerName)
                .containsExactlyInAnyOrder("Alice", "Bob");
    }

    @Test
    void findActiveForTeam_returnsOnlyNonTerminalNonDraftRequests() {
        Team team = em.persist(Team.builder().name("Bandits").build());
        em.persist(UniformRequest.builder().team(team).status(UniformRequestStatus.DELIVERED).build());
        em.persist(UniformRequest.builder().team(team).status(UniformRequestStatus.CANCELLED).build());
        UniformRequest active = em.persist(UniformRequest.builder()
                .team(team).status(UniformRequestStatus.PENDING).build());
        em.flush();
        em.clear();

        assertThat(repository.findActiveForTeam(team.getId()))
                .extracting(UniformRequest::getId)
                .containsExactly(active.getId());
    }

    @Test
    void findCurrentDraftForTeam_returnsTheDraft() {
        Team team = em.persist(Team.builder().name("Bandits").build());
        UniformRequest draft = em.persist(UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build());
        em.persist(UniformRequest.builder().team(team).status(UniformRequestStatus.PENDING).build());
        em.flush();
        em.clear();

        assertThat(repository.findCurrentDraftForTeam(team.getId()))
                .map(UniformRequest::getId)
                .contains(draft.getId());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
cd backend && ./mvnw test -Dtest=UniformRequestRepositoryTest
```

Expected: FAIL — entities/repo missing.

- [ ] **Step 3: Write UniformRequest entity**

```java
package com.dtached.uniform.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.shared.domain.entity.SoftDeletableEntity;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.enums.DesignPath;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "uniform_requests")
@SQLRestriction("deleted_at IS NULL")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class UniformRequest extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by_user_id")
    private User submittedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private UniformRequestStatus status = UniformRequestStatus.DRAFT;

    @Column(name = "needed_by_date")
    private LocalDate neededByDate;

    @Column(name = "first_event_date")
    private LocalDate firstEventDate;

    @Column(name = "shipping_street") private String shippingStreet;
    @Column(name = "shipping_apt")    private String shippingApt;
    @Column(name = "shipping_city")   private String shippingCity;
    @Column(name = "shipping_province") private String shippingProvince;
    @Column(name = "shipping_postal") private String shippingPostal;

    @Enumerated(EnumType.STRING)
    @Column(name = "design_path")
    private DesignPath designPath;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uniform_template_id")
    private UniformTemplate uniformTemplate;

    @Column(name = "primary_color")   private String primaryColor;
    @Column(name = "secondary_color") private String secondaryColor;
    @Column(name = "logo_override_url") private String logoOverrideUrl;

    @Column(name = "font_choice")     private String fontChoice;
    @Column(name = "names_on_back", nullable = false)
    @Builder.Default
    private Boolean namesOnBack = Boolean.FALSE;

    @Column(name = "design_notes", columnDefinition = "TEXT")
    private String designNotes;

    @Column(name = "quote_amount_cents")
    private Integer quoteAmountCents;

    @Column(name = "quote_currency", nullable = false)
    @Builder.Default
    private String quoteCurrency = "CAD";

    @Column(name = "quote_notes", columnDefinition = "TEXT")
    private String quoteNotes;

    @Column(name = "quoted_at")
    private LocalDateTime quotedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quoted_by_user_id")
    private User quotedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @OneToMany(mappedBy = "uniformRequest", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<UniformRequestRosterItem> roster = new ArrayList<>();

    @OneToMany(mappedBy = "uniformRequest", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<UniformRequestFile> files = new ArrayList<>();

    @OneToMany(mappedBy = "uniformRequest", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<UniformRequestStatusEvent> statusEvents = new ArrayList<>();
}
```

- [ ] **Step 4: Write UniformRequestRosterItem entity**

```java
package com.dtached.uniform.domain.entity;

import com.dtached.player.domain.entity.Player;
import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "uniform_request_roster_items")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class UniformRequestRosterItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uniform_request_id", nullable = false)
    private UniformRequest uniformRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id")
    private Player player;

    @Column(name = "player_name", nullable = false)
    private String playerName;

    @Column(name = "jersey_number")
    private Integer jerseyNumber;

    @Column(name = "jersey_size")
    private String jerseySize;

    @Column(name = "shorts_size")
    private String shortsSize;
}
```

- [ ] **Step 5: Write UniformRequestFile entity**

```java
package com.dtached.uniform.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;
import com.dtached.uniform.domain.enums.UniformFileKind;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "uniform_request_files")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class UniformRequestFile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uniform_request_id", nullable = false)
    private UniformRequest uniformRequest;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UniformFileKind kind;

    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;

    @Column(name = "original_filename", nullable = false)
    private String originalFilename;

    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    @Column(name = "mime_type", nullable = false)
    private String mimeType;
}
```

- [ ] **Step 6: Write UniformRequestStatusEvent entity**

```java
package com.dtached.uniform.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.entity.BaseEntity;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "uniform_request_status_events")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class UniformRequestStatusEvent extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uniform_request_id", nullable = false)
    private UniformRequest uniformRequest;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private UniformRequestStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false)
    private UniformRequestStatus toStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_user_id")
    private User changedBy;

    @Column(columnDefinition = "TEXT")
    private String note;
}
```

- [ ] **Step 7: Write all four repositories**

```java
// UniformRequestRepository.java
package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UniformRequestRepository extends JpaRepository<UniformRequest, Long> {

    @Query("""
        SELECT r FROM UniformRequest r
        LEFT JOIN FETCH r.roster
        WHERE r.id = :id
    """)
    Optional<UniformRequest> findByIdWithRoster(@Param("id") Long id);

    @Query("""
        SELECT r FROM UniformRequest r
        WHERE r.team.id = :teamId
          AND r.status NOT IN (
            com.dtached.uniform.domain.enums.UniformRequestStatus.DRAFT,
            com.dtached.uniform.domain.enums.UniformRequestStatus.DELIVERED,
            com.dtached.uniform.domain.enums.UniformRequestStatus.CANCELLED
          )
        ORDER BY r.createdAt DESC
    """)
    List<UniformRequest> findActiveForTeam(@Param("teamId") Long teamId);

    @Query("""
        SELECT r FROM UniformRequest r
        WHERE r.team.id = :teamId
          AND r.status = com.dtached.uniform.domain.enums.UniformRequestStatus.DRAFT
    """)
    Optional<UniformRequest> findCurrentDraftForTeam(@Param("teamId") Long teamId);

    List<UniformRequest> findByStatusOrderByCreatedAtAsc(UniformRequestStatus status);
    List<UniformRequest> findAllByOrderByCreatedAtDesc();
}
```

```java
// UniformRequestFileRepository.java
package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformRequestFile;
import com.dtached.uniform.domain.enums.UniformFileKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UniformRequestFileRepository extends JpaRepository<UniformRequestFile, Long> {
    List<UniformRequestFile> findByUniformRequestId(Long requestId);
    List<UniformRequestFile> findByUniformRequestIdAndKind(Long requestId, UniformFileKind kind);
}
```

```java
// UniformRequestRosterItemRepository.java
package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UniformRequestRosterItemRepository extends JpaRepository<UniformRequestRosterItem, Long> {
    List<UniformRequestRosterItem> findByUniformRequestIdOrderByJerseyNumberAsc(Long requestId);
}
```

```java
// UniformRequestStatusEventRepository.java
package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UniformRequestStatusEventRepository extends JpaRepository<UniformRequestStatusEvent, Long> {
    List<UniformRequestStatusEvent> findByUniformRequestIdOrderByCreatedAtAsc(Long requestId);
}
```

- [ ] **Step 8: Run test to verify it passes**

```bash
cd backend && ./mvnw test -Dtest=UniformRequestRepositoryTest
```

Expected: PASS on all three test methods.

- [ ] **Step 9: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/domain/entity/ \
        backend/src/main/java/com/dtached/uniform/infrastructure/repository/ \
        backend/src/test/java/com/dtached/uniform/infrastructure/repository/UniformRequestRepositoryTest.java
git commit -m "feat(uniform): add UniformRequest aggregate + repositories

Adds UniformRequest entity with three child collections (roster, files,
status events), their entities, and Spring Data repositories with
@Query-hydrated fetches for roster + active-request lookup.

Refs #101"
```

---

## Task 6: UniformTimelineService — business-day arithmetic

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/service/UniformTimelineService.java`
- Create: `backend/src/test/java/com/dtached/uniform/application/service/UniformTimelineServiceTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.dtached.uniform.application.service;

import com.dtached.uniform.application.service.UniformTimelineService.TimelineRange;
import com.dtached.uniform.domain.enums.DesignPath;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class UniformTimelineServiceTest {

    private final UniformTimelineService svc = new UniformTimelineService();

    @Test
    void addBusinessDays_skipsWeekends() {
        // Friday 2026-05-01 + 1 biz day = Monday 2026-05-04
        LocalDate fri = LocalDate.of(2026, 5, 1);
        assertThat(svc.addBusinessDays(fri, 1)).isEqualTo(LocalDate.of(2026, 5, 4));
    }

    @Test
    void addBusinessDays_zero_returnsSameDate() {
        LocalDate day = LocalDate.of(2026, 5, 15);
        assertThat(svc.addBusinessDays(day, 0)).isEqualTo(day);
    }

    @Test
    void estimateInHandRange_standard_returns20to30BusinessDays() {
        LocalDate monday = LocalDate.of(2026, 5, 4);
        TimelineRange range = svc.estimateInHandRange(monday, DesignPath.STANDARD);
        assertThat(range.earliest()).isEqualTo(svc.addBusinessDays(monday, 20));
        assertThat(range.latest()).isEqualTo(svc.addBusinessDays(monday, 30));
    }

    @Test
    void estimateInHandRange_custom_returns30to40BusinessDays() {
        LocalDate monday = LocalDate.of(2026, 5, 4);
        TimelineRange range = svc.estimateInHandRange(monday, DesignPath.CUSTOM);
        assertThat(range.earliest()).isEqualTo(svc.addBusinessDays(monday, 30));
        assertThat(range.latest()).isEqualTo(svc.addBusinessDays(monday, 40));
    }

    @Test
    void estimateInHandRange_nullPath_defaultsToStandardWindow() {
        LocalDate monday = LocalDate.of(2026, 5, 4);
        TimelineRange range = svc.estimateInHandRange(monday, null);
        assertThat(range.earliest()).isEqualTo(svc.addBusinessDays(monday, 20));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
cd backend && ./mvnw test -Dtest=UniformTimelineServiceTest
```

Expected: FAIL — class does not exist.

- [ ] **Step 3: Write the service**

```java
package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.enums.DesignPath;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;

@Service
public class UniformTimelineService {

    public static final int STANDARD_MIN_DAYS = 20; // 4 biz weeks
    public static final int STANDARD_MAX_DAYS = 30; // 6 biz weeks
    public static final int CUSTOM_MIN_DAYS = 30;   // 6 biz weeks
    public static final int CUSTOM_MAX_DAYS = 40;   // 8 biz weeks

    public LocalDate addBusinessDays(LocalDate start, int businessDays) {
        if (businessDays < 0) throw new IllegalArgumentException("businessDays must be >= 0");
        LocalDate current = start;
        int added = 0;
        while (added < businessDays) {
            current = current.plusDays(1);
            DayOfWeek dow = current.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                added++;
            }
        }
        return current;
    }

    public TimelineRange estimateInHandRange(LocalDate fromDate, DesignPath path) {
        int min = (path == DesignPath.CUSTOM) ? CUSTOM_MIN_DAYS : STANDARD_MIN_DAYS;
        int max = (path == DesignPath.CUSTOM) ? CUSTOM_MAX_DAYS : STANDARD_MAX_DAYS;
        return new TimelineRange(addBusinessDays(fromDate, min), addBusinessDays(fromDate, max));
    }

    public record TimelineRange(LocalDate earliest, LocalDate latest) {}
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
cd backend && ./mvnw test -Dtest=UniformTimelineServiceTest
```

Expected: PASS on all five test methods.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/service/UniformTimelineService.java \
        backend/src/test/java/com/dtached/uniform/application/service/UniformTimelineServiceTest.java
git commit -m "feat(uniform): add UniformTimelineService for business-day estimates

Refs #101"
```

---

## Task 7: UniformStatusMachine — guarded transitions

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/service/UniformStatusMachine.java`
- Create: `backend/src/test/java/com/dtached/uniform/application/service/UniformStatusMachineTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.junit.jupiter.api.Test;

import static com.dtached.uniform.domain.enums.UniformRequestStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UniformStatusMachineTest {

    private final UniformStatusMachine sm = new UniformStatusMachine();

    @Test
    void draft_can_transition_to_pending() {
        assertThat(sm.canTransition(DRAFT, PENDING)).isTrue();
    }

    @Test
    void pending_can_transition_to_quoted_or_cancelled() {
        assertThat(sm.canTransition(PENDING, QUOTED)).isTrue();
        assertThat(sm.canTransition(PENDING, CANCELLED)).isTrue();
    }

    @Test
    void quoted_can_transition_to_paid_or_quote_declined_or_quoted_again() {
        assertThat(sm.canTransition(QUOTED, PAID)).isTrue();
        assertThat(sm.canTransition(QUOTED, QUOTE_DECLINED)).isTrue();
        assertThat(sm.canTransition(QUOTED, QUOTED)).isTrue(); // revision
    }

    @Test
    void paid_advances_through_production_shipped_delivered() {
        assertThat(sm.canTransition(PAID, IN_PRODUCTION)).isTrue();
        assertThat(sm.canTransition(IN_PRODUCTION, SHIPPED)).isTrue();
        assertThat(sm.canTransition(SHIPPED, DELIVERED)).isTrue();
    }

    @Test
    void delivered_and_cancelled_are_terminal() {
        assertThat(sm.canTransition(DELIVERED, IN_PRODUCTION)).isFalse();
        assertThat(sm.canTransition(CANCELLED, PENDING)).isFalse();
    }

    @Test
    void draft_cannot_skip_to_paid() {
        assertThat(sm.canTransition(DRAFT, PAID)).isFalse();
    }

    @Test
    void assertTransition_throws_on_illegal() {
        assertThatThrownBy(() -> sm.assertTransition(DRAFT, PAID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DRAFT")
                .hasMessageContaining("PAID");
    }

    @Test
    void cancel_allowed_from_any_non_terminal_state() {
        assertThat(sm.canTransition(DRAFT, CANCELLED)).isTrue();
        assertThat(sm.canTransition(PENDING, CANCELLED)).isTrue();
        assertThat(sm.canTransition(QUOTED, CANCELLED)).isTrue();
        assertThat(sm.canTransition(PAID, CANCELLED)).isTrue();
        assertThat(sm.canTransition(IN_PRODUCTION, CANCELLED)).isTrue();
        assertThat(sm.canTransition(SHIPPED, CANCELLED)).isTrue();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
cd backend && ./mvnw test -Dtest=UniformStatusMachineTest
```

Expected: FAIL — class does not exist.

- [ ] **Step 3: Write the state machine**

```java
package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Component
public class UniformStatusMachine {

    private static final Map<UniformRequestStatus, Set<UniformRequestStatus>> ALLOWED;

    static {
        ALLOWED = new EnumMap<>(UniformRequestStatus.class);
        ALLOWED.put(UniformRequestStatus.DRAFT,
                EnumSet.of(UniformRequestStatus.PENDING, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.PENDING,
                EnumSet.of(UniformRequestStatus.QUOTED, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.QUOTED,
                EnumSet.of(UniformRequestStatus.QUOTED, UniformRequestStatus.PAID,
                           UniformRequestStatus.QUOTE_DECLINED, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.QUOTE_DECLINED,
                EnumSet.of(UniformRequestStatus.PENDING, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.PAID,
                EnumSet.of(UniformRequestStatus.IN_PRODUCTION, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.IN_PRODUCTION,
                EnumSet.of(UniformRequestStatus.SHIPPED, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.SHIPPED,
                EnumSet.of(UniformRequestStatus.DELIVERED, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.DELIVERED, EnumSet.noneOf(UniformRequestStatus.class));
        ALLOWED.put(UniformRequestStatus.CANCELLED, EnumSet.noneOf(UniformRequestStatus.class));
    }

    public boolean canTransition(UniformRequestStatus from, UniformRequestStatus to) {
        if (from == null || to == null) return false;
        return ALLOWED.getOrDefault(from, EnumSet.noneOf(UniformRequestStatus.class)).contains(to);
    }

    public void assertTransition(UniformRequestStatus from, UniformRequestStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException(
                    "Illegal uniform request status transition: " + from + " -> " + to);
        }
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
cd backend && ./mvnw test -Dtest=UniformStatusMachineTest
```

Expected: PASS on all eight test methods.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/service/UniformStatusMachine.java \
        backend/src/test/java/com/dtached/uniform/application/service/UniformStatusMachineTest.java
git commit -m "feat(uniform): add UniformStatusMachine with transition guards

Refs #101"
```

---

## Task 8: UniformRosterSnapshotService — build roster from team players

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/service/UniformRosterSnapshotService.java`
- Create: `backend/src/test/java/com/dtached/uniform/application/service/UniformRosterSnapshotServiceTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.dtached.uniform.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UniformRosterSnapshotServiceTest {

    private final UniformRosterSnapshotService svc = new UniformRosterSnapshotService();

    @Test
    void buildFromTeam_copiesPlayerNameNumberAndSizes() {
        Team team = Team.builder().name("Bandits").build();
        Player alice = Player.builder()
                .firstName("Alice").lastName("Doe").number(7)
                .jerseySize("AM").shortsSize("AM").team(team).build();
        Player bob = Player.builder()
                .firstName("Bob").lastName("Smith").number(9)
                .jerseySize("AL").shortsSize("AL").team(team).build();
        team.getPlayers().add(alice);
        team.getPlayers().add(bob);

        UniformRequest req = UniformRequest.builder().team(team).build();

        List<UniformRequestRosterItem> items = svc.buildFromTeam(req, team);

        assertThat(items).hasSize(2);
        assertThat(items).extracting(UniformRequestRosterItem::getPlayerName)
                .containsExactlyInAnyOrder("Alice Doe", "Bob Smith");
        assertThat(items).allSatisfy(i -> assertThat(i.getUniformRequest()).isSameAs(req));
    }

    @Test
    void buildFromTeam_skipsPlayersMissingName() {
        Team team = Team.builder().name("Bandits").build();
        Player noName = Player.builder().firstName(null).lastName(null).number(1).build();
        team.getPlayers().add(noName);
        UniformRequest req = UniformRequest.builder().team(team).build();

        assertThat(svc.buildFromTeam(req, team)).isEmpty();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
cd backend && ./mvnw test -Dtest=UniformRosterSnapshotServiceTest
```

Expected: FAIL — class does not exist.

- [ ] **Step 3: Write the service**

```java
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
```

- [ ] **Step 4: Run test to verify it passes**

```bash
cd backend && ./mvnw test -Dtest=UniformRosterSnapshotServiceTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/service/UniformRosterSnapshotService.java \
        backend/src/test/java/com/dtached/uniform/application/service/UniformRosterSnapshotServiceTest.java
git commit -m "feat(uniform): add UniformRosterSnapshotService

Refs #101"
```

---

## Task 9: StorageService — design-upload MIME set + 50 MB cap

**Files:**
- Modify: `backend/src/main/java/com/dtached/media/application/service/StorageService.java`

- [ ] **Step 1: Read the existing `ALLOWED_TYPES` + `MAX_SIZE` block**

Skim the constants at the top of the class. We are adding a parallel pair, NOT modifying the existing image-only set (keeps player-photo validation unchanged).

- [ ] **Step 2: Add design-upload constants and a `putDesignUpload` method**

After the existing `PRESIGN_DURATION` constant, add:

```java
    private static final Set<String> ALLOWED_DESIGN_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif",
            "image/svg+xml",
            "application/pdf",
            "application/postscript",              // .ai / .eps
            "application/vnd.adobe.photoshop"      // .psd
    );
    private static final long MAX_DESIGN_SIZE = 50L * 1024 * 1024; // 50 MB
```

Then add a new upload method. Place it next to the existing image upload method (match the existing method's pattern for bucket/endpoint/presign — copy-paste and adjust constants). Exact code:

```java
    /**
     * Upload a design asset (logo, reference image). Accepts PDF + PSD + AI + SVG
     * in addition to raster images. Max 50 MB.
     */
    public String putDesignUpload(MultipartFile file, String keyPrefix) throws IOException {
        if (!enabled) {
            throw new IllegalStateException("Storage not configured");
        }
        if (file.getSize() > MAX_DESIGN_SIZE) {
            throw new IllegalArgumentException("File exceeds 50 MB limit");
        }
        String ct = file.getContentType();
        if (ct == null || !ALLOWED_DESIGN_TYPES.contains(ct)) {
            throw new IllegalArgumentException("Unsupported MIME type: " + ct);
        }
        String key = keyPrefix.replaceAll("/+$", "") + "/" + UUID.randomUUID()
                + "-" + sanitizeFilename(file.getOriginalFilename());
        s3.putObject(PutObjectRequest.builder()
                        .bucket(bucketName).key(key).contentType(ct).build(),
                RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        return key;
    }

    private String sanitizeFilename(String name) {
        if (name == null) return "upload";
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
```

- [ ] **Step 3: Compile**

```bash
cd backend && ./mvnw compile
```

Expected: BUILD SUCCESS.

- [ ] **Step 4: Add a unit test**

Create `backend/src/test/java/com/dtached/media/application/service/StorageServiceDesignUploadTest.java`:

```java
package com.dtached.media.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StorageServiceDesignUploadTest {

    private StorageService svc;

    @BeforeEach
    void setup() {
        svc = new StorageService();
        ReflectionTestUtils.setField(svc, "enabled", false); // force "not configured"
    }

    @Test
    void rejectsUnsupportedMime() {
        ReflectionTestUtils.setField(svc, "enabled", true);
        MockMultipartFile bad = new MockMultipartFile(
                "file", "x.exe", "application/x-msdownload", new byte[]{0});
        assertThatThrownBy(() -> svc.putDesignUpload(bad, "uniform-requests/1/logo"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported MIME");
    }

    @Test
    void rejectsOversize() {
        ReflectionTestUtils.setField(svc, "enabled", true);
        byte[] big = new byte[51 * 1024 * 1024];
        MockMultipartFile big_ = new MockMultipartFile(
                "file", "x.pdf", "application/pdf", big);
        assertThatThrownBy(() -> svc.putDesignUpload(big_, "uniform-requests/1/logo"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("50 MB");
    }

    @Test
    void rejectsWhenNotEnabled() {
        MockMultipartFile ok = new MockMultipartFile(
                "file", "x.pdf", "application/pdf", new byte[]{0});
        assertThatThrownBy(() -> svc.putDesignUpload(ok, "uniform-requests/1/logo"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not configured");
    }
}
```

- [ ] **Step 5: Run the test**

```bash
cd backend && ./mvnw test -Dtest=StorageServiceDesignUploadTest
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/dtached/media/application/service/StorageService.java \
        backend/src/test/java/com/dtached/media/application/service/StorageServiceDesignUploadTest.java
git commit -m "feat(media): add putDesignUpload with 50MB cap + design-asset MIME set

Refs #101"
```

---

## Task 10: UniformRequestSubmitted domain event

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/domain/event/UniformRequestSubmitted.java`

- [ ] **Step 1: Write the event record**

```java
package com.dtached.uniform.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.time.Instant;

public record UniformRequestSubmitted(
        Long uniformRequestId,
        Long teamId,
        Long submittedByUserId,
        Instant occurredAt
) implements DomainEvent {

    public static UniformRequestSubmitted of(Long uniformRequestId, Long teamId, Long submittedByUserId) {
        return new UniformRequestSubmitted(uniformRequestId, teamId, submittedByUserId, Instant.now());
    }
}
```

- [ ] **Step 2: Compile**

```bash
cd backend && ./mvnw compile
```

Expected: BUILD SUCCESS. If `DomainEvent` interface has required methods, adjust by copying from `com.dtached.player.domain.event.PlayerCardIssued` as a template.

- [ ] **Step 3: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/domain/event/UniformRequestSubmitted.java
git commit -m "feat(uniform): add UniformRequestSubmitted domain event

Refs #101"
```

---

## Task 11: UniformRequestService — draft CRUD + submit flow

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/service/UniformRequestService.java`
- Create: `backend/src/test/java/com/dtached/uniform/application/service/UniformRequestServiceTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.dtached.uniform.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.domain.event.UniformRequestSubmitted;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UniformRequestServiceTest {

    @Mock private UniformRequestRepository requestRepo;
    @Mock private UniformRequestStatusEventRepository eventRepo;
    @Mock private TeamRepository teamRepo;
    @Mock private UserRepository userRepo;
    @Mock private UniformStatusMachine statusMachine;
    @Mock private UniformRosterSnapshotService snapshotService;
    @Mock private ApplicationEventPublisher publisher;
    @Mock private AuditService auditService;

    @InjectMocks private UniformRequestService service;

    private Team team;
    private User coach;

    @BeforeEach
    void seed() {
        team = Team.builder().name("Bandits").build();
        team.setId(1L);
        coach = User.builder().id(10L).build();
    }

    @Test
    void getOrCreateDraft_returnsExistingDraft() {
        UniformRequest existing = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build();
        existing.setId(99L);
        when(requestRepo.findCurrentDraftForTeam(1L)).thenReturn(Optional.of(existing));

        UniformRequest result = service.getOrCreateDraft(1L);

        assertThat(result.getId()).isEqualTo(99L);
        verify(requestRepo, never()).save(any());
    }

    @Test
    void getOrCreateDraft_createsNewDraftWhenNone() {
        when(requestRepo.findCurrentDraftForTeam(1L)).thenReturn(Optional.empty());
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(requestRepo.save(any())).thenAnswer(inv -> {
            UniformRequest r = inv.getArgument(0);
            r.setId(42L);
            return r;
        });

        UniformRequest result = service.getOrCreateDraft(1L);

        assertThat(result.getStatus()).isEqualTo(UniformRequestStatus.DRAFT);
        assertThat(result.getTeam()).isSameAs(team);
    }

    @Test
    void submit_transitionsFromDraftToPending_writesStatusEvent_publishesDomainEvent() {
        UniformRequest draft = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build();
        draft.setId(42L);
        when(requestRepo.findById(42L)).thenReturn(Optional.of(draft));
        when(userRepo.findById(10L)).thenReturn(Optional.of(coach));
        when(snapshotService.buildFromTeam(draft, team)).thenReturn(java.util.List.of());
        when(requestRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UniformRequest result = service.submit(42L, 10L);

        verify(statusMachine).assertTransition(UniformRequestStatus.DRAFT, UniformRequestStatus.PENDING);
        assertThat(result.getStatus()).isEqualTo(UniformRequestStatus.PENDING);
        assertThat(result.getSubmittedAt()).isNotNull();
        assertThat(result.getSubmittedBy()).isSameAs(coach);

        ArgumentCaptor<UniformRequestStatusEvent> evCap = ArgumentCaptor.forClass(UniformRequestStatusEvent.class);
        verify(eventRepo).save(evCap.capture());
        assertThat(evCap.getValue().getFromStatus()).isEqualTo(UniformRequestStatus.DRAFT);
        assertThat(evCap.getValue().getToStatus()).isEqualTo(UniformRequestStatus.PENDING);

        ArgumentCaptor<UniformRequestSubmitted> domainCap = ArgumentCaptor.forClass(UniformRequestSubmitted.class);
        verify(publisher).publishEvent(domainCap.capture());
        assertThat(domainCap.getValue().uniformRequestId()).isEqualTo(42L);
    }

    @Test
    void submit_fromNonDraft_throws() {
        UniformRequest pending = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.PENDING).build();
        pending.setId(42L);
        when(requestRepo.findById(42L)).thenReturn(Optional.of(pending));
        doThrow(new IllegalStateException("bad"))
                .when(statusMachine).assertTransition(UniformRequestStatus.PENDING, UniformRequestStatus.PENDING);

        assertThatThrownBy(() -> service.submit(42L, 10L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void audit_failure_does_not_roll_back_submit() {
        UniformRequest draft = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build();
        draft.setId(42L);
        when(requestRepo.findById(42L)).thenReturn(Optional.of(draft));
        when(userRepo.findById(10L)).thenReturn(Optional.of(coach));
        when(snapshotService.buildFromTeam(draft, team)).thenReturn(java.util.List.of());
        when(requestRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("audit down")).when(eventRepo).save(any());

        // should not throw — audit failures must be best-effort
        UniformRequest result = service.submit(42L, 10L);
        assertThat(result.getStatus()).isEqualTo(UniformRequestStatus.PENDING);
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
cd backend && ./mvnw test -Dtest=UniformRequestServiceTest
```

Expected: FAIL — class does not exist.

- [ ] **Step 3: Write the service**

```java
package com.dtached.uniform.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.domain.event.UniformRequestSubmitted;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class UniformRequestService {

    private final UniformRequestRepository requestRepo;
    private final UniformRequestStatusEventRepository eventRepo;
    private final TeamRepository teamRepo;
    private final UserRepository userRepo;
    private final UniformStatusMachine statusMachine;
    private final UniformRosterSnapshotService snapshotService;
    private final ApplicationEventPublisher publisher;
    private final AuditService auditService;

    @Transactional
    public UniformRequest getOrCreateDraft(Long teamId) {
        Optional<UniformRequest> existing = requestRepo.findCurrentDraftForTeam(teamId);
        if (existing.isPresent()) return existing.get();
        Team team = teamRepo.findById(teamId)
                .orElseThrow(() -> new EntityNotFoundException("Team not found: " + teamId));
        UniformRequest draft = UniformRequest.builder()
                .team(team)
                .status(UniformRequestStatus.DRAFT)
                .primaryColor(team.getPrimaryColor())
                .secondaryColor(team.getSecondaryColor())
                .build();
        return requestRepo.save(draft);
    }

    @Transactional(readOnly = true)
    public UniformRequest getById(Long id) {
        return requestRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("UniformRequest not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<UniformRequest> listAll() {
        return requestRepo.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<UniformRequest> listByStatus(UniformRequestStatus status) {
        return requestRepo.findByStatusOrderByCreatedAtAsc(status);
    }

    @Transactional
    public UniformRequest submit(Long requestId, Long submittingUserId) {
        UniformRequest req = getById(requestId);
        statusMachine.assertTransition(req.getStatus(), UniformRequestStatus.PENDING);

        User submitter = userRepo.findById(submittingUserId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + submittingUserId));

        List<UniformRequestRosterItem> snapshot = snapshotService.buildFromTeam(req, req.getTeam());
        req.getRoster().clear();
        req.getRoster().addAll(snapshot);

        UniformRequestStatus from = req.getStatus();
        req.setStatus(UniformRequestStatus.PENDING);
        req.setSubmittedBy(submitter);
        req.setSubmittedAt(LocalDateTime.now());
        UniformRequest saved = requestRepo.save(req);

        // Audit — best-effort (per CLAUDE.md audit rule)
        try {
            eventRepo.save(UniformRequestStatusEvent.builder()
                    .uniformRequest(saved)
                    .fromStatus(from)
                    .toStatus(UniformRequestStatus.PENDING)
                    .changedBy(submitter)
                    .note("Coach submitted draft")
                    .build());
        } catch (Exception e) {
            log.warn("Failed to write status event for submit of request {}: {}", requestId, e.getMessage());
        }

        publisher.publishEvent(UniformRequestSubmitted.of(saved.getId(), req.getTeam().getId(), submittingUserId));
        return saved;
    }
}
```

Note: the test-only `getOrCreateDraft` + `submit` paths are covered. The full `updateDraft` method that writes field-by-field changes from the wizard will be added in Task 13 (controller wiring).

- [ ] **Step 4: Run test to verify it passes**

```bash
cd backend && ./mvnw test -Dtest=UniformRequestServiceTest
```

Expected: PASS on all five test methods.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/service/UniformRequestService.java \
        backend/src/test/java/com/dtached/uniform/application/service/UniformRequestServiceTest.java
git commit -m "feat(uniform): add UniformRequestService with draft + submit

Refs #101"
```

---

## Task 12: DTOs + MapStruct mapper

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/api/dto/request/SaveUniformDraftRequest.java`
- Create: `backend/src/main/java/com/dtached/uniform/api/dto/request/RosterItemDto.java`
- Create: `backend/src/main/java/com/dtached/uniform/api/dto/response/UniformRequestResponse.java`
- Create: `backend/src/main/java/com/dtached/uniform/api/dto/response/UniformTemplateResponse.java`
- Create: `backend/src/main/java/com/dtached/uniform/api/mapper/UniformRequestMapper.java`

- [ ] **Step 1: Write SaveUniformDraftRequest.java**

```java
package com.dtached.uniform.api.dto.request;

import com.dtached.uniform.domain.enums.DesignPath;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record SaveUniformDraftRequest(
        @Size(max = 200) String shippingStreet,
        @Size(max = 80)  String shippingApt,
        @Size(max = 120) String shippingCity,
        @Size(max = 60)  String shippingProvince,
        @Size(max = 20)  String shippingPostal,
        LocalDate firstEventDate,
        LocalDate neededByDate,
        DesignPath designPath,
        Long uniformTemplateId,
        @Size(max = 32) String primaryColor,
        @Size(max = 32) String secondaryColor,
        @Size(max = 40) String fontChoice,
        Boolean namesOnBack,
        String designNotes,
        List<RosterItemDto> roster
) {}
```

- [ ] **Step 2: Write RosterItemDto.java**

```java
package com.dtached.uniform.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RosterItemDto(
        Long playerId,
        @NotBlank @Size(max = 160) String playerName,
        Integer jerseyNumber,
        @Size(max = 10) String jerseySize,
        @Size(max = 10) String shortsSize
) {}
```

- [ ] **Step 3: Write UniformRequestResponse.java**

```java
package com.dtached.uniform.api.dto.response;

import com.dtached.uniform.domain.enums.DesignPath;
import com.dtached.uniform.domain.enums.UniformRequestStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record UniformRequestResponse(
        Long id,
        Long teamId,
        String teamName,
        UniformRequestStatus status,
        String shippingStreet,
        String shippingApt,
        String shippingCity,
        String shippingProvince,
        String shippingPostal,
        LocalDate neededByDate,
        LocalDate firstEventDate,
        DesignPath designPath,
        Long uniformTemplateId,
        String primaryColor,
        String secondaryColor,
        String logoOverrideUrl,
        String fontChoice,
        Boolean namesOnBack,
        String designNotes,
        Integer quoteAmountCents,
        String quoteCurrency,
        LocalDateTime submittedAt,
        LocalDateTime createdAt,
        List<RosterItemResponse> roster
) {
    public record RosterItemResponse(
            Long id, Long playerId, String playerName,
            Integer jerseyNumber, String jerseySize, String shortsSize) {}
}
```

- [ ] **Step 4: Write UniformTemplateResponse.java**

```java
package com.dtached.uniform.api.dto.response;

public record UniformTemplateResponse(
        Long id,
        String code,
        String displayName,
        String previewUrl,
        Integer displayOrder,
        Boolean active
) {}
```

- [ ] **Step 5: Write UniformRequestMapper.java**

```java
package com.dtached.uniform.api.mapper;

import com.dtached.uniform.api.dto.request.RosterItemDto;
import com.dtached.uniform.api.dto.request.SaveUniformDraftRequest;
import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.dto.response.UniformRequestResponse.RosterItemResponse;
import com.dtached.uniform.api.dto.response.UniformTemplateResponse;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.entity.UniformTemplate;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface UniformRequestMapper {

    @Mapping(target = "teamId",             source = "team.id")
    @Mapping(target = "teamName",           source = "team.name")
    @Mapping(target = "uniformTemplateId",  source = "uniformTemplate.id")
    @Mapping(target = "roster",             source = "roster")
    UniformRequestResponse toResponse(UniformRequest req);

    @Mapping(target = "id",         source = "id")
    @Mapping(target = "playerId",   source = "player.id")
    RosterItemResponse toRosterResponse(UniformRequestRosterItem item);

    List<UniformRequestResponse> toResponseList(List<UniformRequest> list);

    UniformTemplateResponse toTemplateResponse(UniformTemplate t);

    List<UniformTemplateResponse> toTemplateResponseList(List<UniformTemplate> list);

    default UniformRequestRosterItem fromDto(RosterItemDto dto) {
        return UniformRequestRosterItem.builder()
                .playerName(dto.playerName())
                .jerseyNumber(dto.jerseyNumber())
                .jerseySize(dto.jerseySize())
                .shortsSize(dto.shortsSize())
                .build();
    }
}
```

- [ ] **Step 6: Compile**

```bash
cd backend && ./mvnw compile
```

Expected: BUILD SUCCESS; MapStruct generates the impl class in target/.

- [ ] **Step 7: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/api/dto/ \
        backend/src/main/java/com/dtached/uniform/api/mapper/
git commit -m "feat(uniform): add request/response DTOs + MapStruct mapper

Refs #101"
```

---

## Task 13: CoachUniformRequestController — draft/update/submit/get endpoints

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/api/controller/CoachUniformRequestController.java`
- Modify: `backend/src/main/java/com/dtached/uniform/application/service/UniformRequestService.java` (add `updateDraft` method)
- Create: `backend/src/test/java/com/dtached/uniform/api/controller/CoachUniformRequestControllerTest.java`

- [ ] **Step 1: Add `updateDraft` to UniformRequestService**

Append to the service (after `submit`):

```java
    @Transactional
    public UniformRequest updateDraft(Long requestId, SaveUniformDraftRequest body) {
        UniformRequest req = getById(requestId);
        if (req.getStatus() != UniformRequestStatus.DRAFT) {
            throw new IllegalStateException("Can only edit DRAFT requests; current status: " + req.getStatus());
        }
        if (body.shippingStreet() != null)   req.setShippingStreet(body.shippingStreet());
        if (body.shippingApt() != null)      req.setShippingApt(body.shippingApt());
        if (body.shippingCity() != null)     req.setShippingCity(body.shippingCity());
        if (body.shippingProvince() != null) req.setShippingProvince(body.shippingProvince());
        if (body.shippingPostal() != null)   req.setShippingPostal(body.shippingPostal());
        if (body.firstEventDate() != null)   req.setFirstEventDate(body.firstEventDate());
        if (body.neededByDate() != null)     req.setNeededByDate(body.neededByDate());
        if (body.designPath() != null)       req.setDesignPath(body.designPath());
        if (body.primaryColor() != null)     req.setPrimaryColor(body.primaryColor());
        if (body.secondaryColor() != null)   req.setSecondaryColor(body.secondaryColor());
        if (body.fontChoice() != null)       req.setFontChoice(body.fontChoice());
        if (body.namesOnBack() != null)      req.setNamesOnBack(body.namesOnBack());
        if (body.designNotes() != null)      req.setDesignNotes(body.designNotes());
        if (body.uniformTemplateId() != null) {
            templateRepo.findById(body.uniformTemplateId()).ifPresent(req::setUniformTemplate);
        }
        // roster is replaced when provided (coach-edit flow)
        if (body.roster() != null) {
            req.getRoster().clear();
            for (RosterItemDto dto : body.roster()) {
                req.getRoster().add(UniformRequestRosterItem.builder()
                        .uniformRequest(req)
                        .playerName(dto.playerName())
                        .jerseyNumber(dto.jerseyNumber())
                        .jerseySize(dto.jerseySize())
                        .shortsSize(dto.shortsSize())
                        .build());
            }
        }
        return requestRepo.save(req);
    }
```

Add imports + field:
```java
import com.dtached.uniform.api.dto.request.RosterItemDto;
import com.dtached.uniform.api.dto.request.SaveUniformDraftRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.infrastructure.repository.UniformTemplateRepository;

// in fields section:
private final UniformTemplateRepository templateRepo;
```

- [ ] **Step 2: Write CoachUniformRequestController.java**

```java
package com.dtached.uniform.api.controller;

import com.dtached.auth.application.service.AuthenticatedUserService;
import com.dtached.uniform.api.dto.request.SaveUniformDraftRequest;
import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.dto.response.UniformTemplateResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.infrastructure.repository.UniformTemplateRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/coach/uniform-requests")
@PreAuthorize("hasRole('COACH') or hasRole('ADMIN')")
@RequiredArgsConstructor
public class CoachUniformRequestController {

    private final UniformRequestService service;
    private final UniformRequestMapper mapper;
    private final UniformTemplateRepository templateRepo;
    private final AuthenticatedUserService authUser;

    @GetMapping("/templates")
    public ResponseEntity<java.util.List<UniformTemplateResponse>> templates() {
        return ResponseEntity.ok(
                mapper.toTemplateResponseList(templateRepo.findByActiveTrueOrderByDisplayOrderAsc()));
    }

    @PostMapping("/teams/{teamId}/draft")
    public ResponseEntity<UniformRequestResponse> openDraft(@PathVariable Long teamId) {
        UniformRequest draft = service.getOrCreateDraft(teamId);
        return ResponseEntity.ok(mapper.toResponse(draft));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UniformRequestResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(mapper.toResponse(service.getById(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UniformRequestResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SaveUniformDraftRequest body) {
        return ResponseEntity.ok(mapper.toResponse(service.updateDraft(id, body)));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<UniformRequestResponse> submit(@PathVariable Long id) {
        Long userId = authUser.currentUserId();
        return ResponseEntity.ok(mapper.toResponse(service.submit(id, userId)));
    }
}
```

If `AuthenticatedUserService` does not exist, replace with a grep-verified equivalent (search `grep -r "currentUserId" backend/src/main/java`). Prior to executing this step, run that grep to find the right auth helper.

- [ ] **Step 3: Write a @WebMvcTest controller slice test**

```java
package com.dtached.uniform.api.controller;

import com.dtached.auth.application.service.AuthenticatedUserService;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformTemplateRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.mvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CoachUniformRequestController.class)
class CoachUniformRequestControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper om;
    @MockBean private UniformRequestService service;
    @MockBean private UniformRequestMapper mapper;
    @MockBean private UniformTemplateRepository templateRepo;
    @MockBean private AuthenticatedUserService authUser;

    @Test
    @WithMockUser(roles = "COACH")
    void openDraft_returns200() throws Exception {
        UniformRequest req = UniformRequest.builder()
                .team(Team.builder().name("Bandits").build())
                .status(UniformRequestStatus.DRAFT).build();
        when(service.getOrCreateDraft(1L)).thenReturn(req);

        mvc.perform(post("/api/coach/uniform-requests/teams/1/draft"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "COACH")
    void submit_callsServiceWithCurrentUser() throws Exception {
        when(authUser.currentUserId()).thenReturn(10L);
        UniformRequest req = UniformRequest.builder()
                .team(Team.builder().name("Bandits").build())
                .status(UniformRequestStatus.PENDING).build();
        when(service.submit(eq(42L), eq(10L))).thenReturn(req);

        mvc.perform(post("/api/coach/uniform-requests/42/submit"))
                .andExpect(status().isOk());
    }

    @Test
    void anonymous_user_is_forbidden() throws Exception {
        mvc.perform(get("/api/coach/uniform-requests/42"))
                .andExpect(status().isUnauthorized());
    }
}
```

- [ ] **Step 4: Run tests**

```bash
cd backend && ./mvnw test -Dtest=CoachUniformRequestControllerTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/api/controller/CoachUniformRequestController.java \
        backend/src/main/java/com/dtached/uniform/application/service/UniformRequestService.java \
        backend/src/test/java/com/dtached/uniform/api/controller/CoachUniformRequestControllerTest.java
git commit -m "feat(uniform): add coach-facing uniform request REST controller

Refs #101"
```

---

## Task 14: AdminUniformRequestController — list + detail endpoints

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/api/controller/AdminUniformRequestController.java`
- Create: `backend/src/test/java/com/dtached/uniform/api/controller/AdminUniformRequestControllerTest.java`

- [ ] **Step 1: Write the controller**

```java
package com.dtached.uniform.api.controller;

import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/uniform-requests")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUniformRequestController {

    private final UniformRequestService service;
    private final UniformRequestMapper mapper;

    @GetMapping
    public ResponseEntity<List<UniformRequestResponse>> list(
            @RequestParam(required = false) UniformRequestStatus status) {
        List<UniformRequestResponse> out = (status == null)
                ? mapper.toResponseList(service.listAll())
                : mapper.toResponseList(service.listByStatus(status));
        return ResponseEntity.ok(out);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UniformRequestResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(mapper.toResponse(service.getById(id)));
    }
}
```

- [ ] **Step 2: Write a @WebMvcTest**

```java
package com.dtached.uniform.api.controller;

import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.mvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdminUniformRequestController.class)
class AdminUniformRequestControllerTest {

    @Autowired private MockMvc mvc;
    @MockBean private UniformRequestService service;
    @MockBean private UniformRequestMapper mapper;

    @Test
    @WithMockUser(roles = "ADMIN")
    void list_withoutFilter_returnsAll() throws Exception {
        when(service.listAll()).thenReturn(List.of());
        when(mapper.toResponseList(List.of())).thenReturn(List.of());

        mvc.perform(get("/api/admin/uniform-requests"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void list_withStatusFilter_callsListByStatus() throws Exception {
        when(service.listByStatus(UniformRequestStatus.PENDING)).thenReturn(List.of());
        when(mapper.toResponseList(List.of())).thenReturn(List.of());

        mvc.perform(get("/api/admin/uniform-requests?status=PENDING"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "COACH")
    void non_admin_is_forbidden() throws Exception {
        mvc.perform(get("/api/admin/uniform-requests"))
                .andExpect(status().isForbidden());
    }
}
```

- [ ] **Step 3: Run tests**

```bash
cd backend && ./mvnw test -Dtest=AdminUniformRequestControllerTest
```

Expected: PASS on all three test methods.

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/api/controller/AdminUniformRequestController.java \
        backend/src/test/java/com/dtached/uniform/api/controller/AdminUniformRequestControllerTest.java
git commit -m "feat(uniform): add admin-facing uniform request list/detail controller

Refs #101"
```

---

## Task 15: UniformEmailListener — PENDING notification

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/infrastructure/email/UniformEmailListener.java`
- Create: `backend/src/test/java/com/dtached/uniform/infrastructure/email/UniformEmailListenerTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.dtached.uniform.infrastructure.email;

import com.dtached.notification.application.service.EmailService;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.event.UniformRequestSubmitted;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformEmailListenerTest {

    @Mock private EmailService emailService;
    @Mock private UniformRequestService uniformService;
    @InjectMocks private UniformEmailListener listener;

    @Test
    void onSubmitted_sendsEmailToAdminRecipient() {
        ReflectionTestUtils.setField(listener, "adminRecipient", "info@dtachedsports.com");
        Team team = Team.builder().name("Bandits").build();
        team.setId(1L);
        UniformRequest req = UniformRequest.builder().team(team).build();
        req.setId(42L);
        when(uniformService.getById(42L)).thenReturn(req);

        listener.onSubmitted(UniformRequestSubmitted.of(42L, 1L, 10L));

        ArgumentCaptor<String> to = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(to.capture(), subject.capture(), body.capture());
        assertThat(to.getValue()).isEqualTo("info@dtachedsports.com");
        assertThat(subject.getValue()).contains("uniform").contains("Bandits");
        assertThat(body.getValue()).contains("42");
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
cd backend && ./mvnw test -Dtest=UniformEmailListenerTest
```

Expected: FAIL — listener does not exist.

- [ ] **Step 3: Write the listener**

```java
package com.dtached.uniform.infrastructure.email;

import com.dtached.notification.application.service.EmailService;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.event.UniformRequestSubmitted;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
@RequiredArgsConstructor
public class UniformEmailListener {

    private final EmailService emailService;
    private final UniformRequestService uniformService;

    @Value("${dtached.uniform.admin-recipient:info@dtachedsports.com}")
    private String adminRecipient;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retry(name = "email", fallbackMethod = "onSubmittedFallback")
    public void onSubmitted(UniformRequestSubmitted event) {
        UniformRequest req = uniformService.getById(event.uniformRequestId());
        String teamName = req.getTeam() != null ? req.getTeam().getName() : "Unknown team";
        String subject = "New uniform request from " + teamName;
        String body = "A new uniform request has been submitted.\n\n"
                + "Request ID: " + req.getId() + "\n"
                + "Team: " + teamName + "\n"
                + "Roster size: " + req.getRoster().size() + "\n"
                + "Design path: " + req.getDesignPath() + "\n\n"
                + "Review it in the admin console.";
        emailService.send(adminRecipient, subject, body);
    }

    @SuppressWarnings("unused")
    public void onSubmittedFallback(UniformRequestSubmitted event, Throwable ex) {
        log.error("Failed to send uniform-submitted email for request {}: {}",
                event.uniformRequestId(), ex.getMessage());
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
cd backend && ./mvnw test -Dtest=UniformEmailListenerTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/infrastructure/email/UniformEmailListener.java \
        backend/src/test/java/com/dtached/uniform/infrastructure/email/UniformEmailListenerTest.java
git commit -m "feat(uniform): notify admin by email on PENDING transition

Refs #101"
```

---

## Task 16: Integration smoke — run the whole test suite + manual API check

**Files:**
- None modified.

- [ ] **Step 1: Run the full backend test suite**

```bash
cd backend && ./mvnw test
```

Expected: BUILD SUCCESS. All existing tests + all new uniform tests pass.

- [ ] **Step 2: Run the app and exercise the new endpoints with curl**

Start the backend:

```bash
cd backend && ./mvnw spring-boot:run
```

In another terminal, run the smoke script (adjust `$BASE` and bearer token as appropriate):

```bash
BASE=http://localhost:8080
# Obtain a coach token via your normal login flow; export as COACH_JWT.

# 1. Open draft for team 1
curl -s -X POST "$BASE/api/coach/uniform-requests/teams/1/draft" \
     -H "Authorization: Bearer $COACH_JWT" | jq .

# 2. Fetch active templates
curl -s "$BASE/api/coach/uniform-requests/templates" \
     -H "Authorization: Bearer $COACH_JWT" | jq .

# 3. Update draft (replace {ID} with the draft id from step 1)
curl -s -X PUT "$BASE/api/coach/uniform-requests/{ID}" \
     -H "Authorization: Bearer $COACH_JWT" \
     -H "Content-Type: application/json" \
     -d '{"shippingStreet":"123 Main","shippingCity":"Montreal","designPath":"CUSTOM","namesOnBack":true}' | jq .

# 4. Submit
curl -s -X POST "$BASE/api/coach/uniform-requests/{ID}/submit" \
     -H "Authorization: Bearer $COACH_JWT" | jq .

# 5. Verify admin can see it
curl -s "$BASE/api/admin/uniform-requests?status=PENDING" \
     -H "Authorization: Bearer $ADMIN_JWT" | jq .
```

Expected:
- Step 1 returns `"status": "DRAFT"` with an id.
- Step 2 returns `[]` (no templates seeded active yet).
- Step 3 returns the updated draft.
- Step 4 returns `"status": "PENDING"` with `submittedAt` populated.
- Step 5 returns the submitted request in the list.
- Check server logs for `UniformEmailListener` firing (may log the email send).

- [ ] **Step 3: Commit any last tweaks needed to make smoke pass**

If smoke revealed a bug, fix it + add a regression test, commit with a descriptive message. If smoke passed cleanly, no commit needed.

- [ ] **Step 4: Push the branch**

```bash
git push -u origin feat/101a-uniform-request-backend-intake
```

- [ ] **Step 5: Open PR referencing issue #101**

```bash
gh pr create --title "feat: uniform request backend intake (PR 1 of 4)" --body "$(cat <<'EOF'
## Summary
- Adds the backend half of the uniform request intake flow: coach can create/save/submit a draft, admin can list/view submissions, and email notifies admin on submission.
- New `com.dtached.uniform` module: entities, repositories, services, controllers, DTOs, email listener.
- Extends StorageService with a 50 MB design-upload path (PDF/SVG/AI/PSD + images).
- No quote, no payment, no PDF/CSV — those land in follow-up PRs.

## Test plan
- [ ] `./mvnw test` all green
- [ ] Smoke: curl through draft → update → submit → admin list (see plan doc Task 16)
- [ ] Verify email fires on submit (check server logs / Postmark dashboard)

Refs #101

🤖 Generated with [Claude Code](https://claude.com/claude-code)
EOF
)"
```

- [ ] **Step 6: Wait for CI, get review, merge. Then write Plan 2 (frontend intake).**

---

## Self-review checklist (already run)

- [x] **Spec coverage:** every section of the backend half of the spec maps to a task above (entities, services, status machine, timeline, roster snapshot, storage extension, controllers, email, audit). Quote/payment/PDF/CSV are explicitly out of scope for PR 1.
- [x] **Placeholder scan:** no TBD / TODO / "similar to"; every code block is complete.
- [x] **Type consistency:** `UniformRequest.roster` is `List<UniformRequestRosterItem>`; mapper, service, and controller all use this type. Enum names match across tasks (`UniformRequestStatus`, `DesignPath`, `UniformFileKind`).
- [x] **Scope:** 16 tasks, each 2–5 min + a longer smoke at the end. Produces a fully testable backend API shippable on its own.

## Out of scope (later plans)

- **Plan 2 — Frontend intake:** wizard, coach dashboard card, admin list page + drawer, translations, dateUtils, API client.
- **Plan 3 — Quote & Stripe payment:** `UniformRequestCheckoutStrategy`, quote tab, quote-review screen, payment listener.
- **Plan 4 — Exports & polish:** factory PDF, roster CSV, pending-count badge, coach profile line-item, templates seed images.
