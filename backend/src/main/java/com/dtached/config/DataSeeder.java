package com.dtached.config;

import com.dtached.coach.domain.entity.CoachDivisionScope;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerCard;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamInvite;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.coach.infrastructure.repository.CoachDivisionScopeRepository;
import com.dtached.player.infrastructure.repository.PlayerCardRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamInviteRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamInvite;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamInviteRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerCard;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.player.infrastructure.repository.PlayerCardRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

/**
 * Seeds the database with test data on startup.
 *
 * <p>Profiles:
 * <ul>
 *   <li>{@code dev}, {@code local}, {@code test} — minimal seed (admin + coach + staff + 1 team)</li>
 *   <li>{@code staging} — full multi-team seed (admin, coaches, players, divisions, invites, etc.)</li>
 * </ul>
 *
 * <p><strong>All seeded user passwords:</strong> {@code password123}
 */
@Component
@RequiredArgsConstructor
@Slf4j
@Profile({"dev", "local", "test", "staging"})
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PlayerRepository playerRepository;
    private final PlayerCardRepository playerCardRepository;
    private final TeamDivisionRepository teamDivisionRepository;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    private final CoachDivisionScopeRepository coachDivisionScopeRepository;
    private final TeamInviteRepository teamInviteRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Database already has users, skipping seed.");
            return;
        }

        String encoded = passwordEncoder.encode("password123");

        // ── Base seed (all profiles) ────────────────────────────
        User admin = userRepository.save(User.builder()
                .email("admin@dtached.com").passwordHash(encoded)
                .firstName("Admin").lastName("Dtached").role(UserRole.ADMIN).emailConfirmed(true).build());

        User coach = userRepository.save(User.builder()
                .email("coach@dtached.com").passwordHash(encoded)
                .firstName("Coach").lastName("Dtached").role(UserRole.COACH)
                .accountType(AccountType.COACH).emailConfirmed(true).build());

        userRepository.save(User.builder()
                .email("staff@dtached.com").passwordHash(encoded)
                .firstName("Staff").lastName("Dtached").role(UserRole.STAFF).emailConfirmed(true).build());

        Team dtached = teamRepository.save(Team.builder()
                .name("Dtached").type("7v7").status("APPROVED")
                .teamTag("DTCH0001")
                .city("Montréal").provinceState("QC")
                .bio("The official Dtached football program.")
                .gp(0).wins(0).losses(0).ties(0).pts(0).pf(0).pa(0).pd(0).build());

        teamStaffRepository.save(TeamStaff.builder().user(coach).team(dtached).role(TeamStaffRole.HEAD_COACH).build());

        log.info("✅ Seeded base: 1 admin, 1 coach, 1 staff, 1 team (Dtached).");

        // ── Staging-only: rich multi-team data ──────────────────
        if (!isStagingProfile()) {
            return;
        }

        log.info("🎭 Staging profile — seeding multi-team test data...");

        // ── Additional Teams ────────────────────────────────────
        Team blitz = teamRepository.save(Team.builder()
                .name("Montreal Blitz").type("7v7").status("APPROVED")
                .teamTag("BLTZ0001")
                .city("Montreal").provinceState("QC").bio("Elite Montreal 7v7 program.")
                .gp(4).wins(3).losses(1).ties(0).pts(6).pf(120).pa(84).pd(36).build());

        Team rush = teamRepository.save(Team.builder()
                .name("Ottawa Rush").type("7v7").status("APPROVED")
                .teamTag("RUSH0001")
                .city("Ottawa").provinceState("ON").bio("Ottawa's premier 7v7 team.")
                .gp(4).wins(2).losses(2).ties(0).pts(4).pf(96).pa(100).pd(-4).build());

        Team titans = teamRepository.save(Team.builder()
                .name("Toronto Titans").type("7v7").status("APPROVED")
                .teamTag("TITN0001")
                .city("Toronto").provinceState("ON").bio("Toronto's rising 7v7 squad.")
                .gp(0).wins(0).losses(0).ties(0).pts(0).pf(0).pa(0).pd(0).build());

        teamRepository.save(Team.builder()
                .name("Laval Phoenix").type("7v7").status("PENDING")
                .teamTag("PHNX0001")
                .city("Laval").provinceState("QC").bio("Pending approval.")
                .gp(0).wins(0).losses(0).ties(0).pts(0).pf(0).pa(0).pd(0).build());

        // ── Additional Coaches ──────────────────────────────────
        User coachCarter = userRepository.save(User.builder()
                .email("coach.carter@dtached.com").passwordHash(encoded)
                .firstName("Marcus").lastName("Carter").role(UserRole.COACH)
                .accountType(AccountType.COACH).emailConfirmed(true).build());

        User coachWilliams = userRepository.save(User.builder()
                .email("coach.williams@dtached.com").passwordHash(encoded)
                .firstName("Dwayne").lastName("Williams").role(UserRole.COACH)
                .accountType(AccountType.COACH).emailConfirmed(true).build());

        User coachDubois = userRepository.save(User.builder()
                .email("coach.dubois@dtached.com").passwordHash(encoded)
                .firstName("Jean").lastName("Dubois").role(UserRole.COACH)
                .accountType(AccountType.COACH).emailConfirmed(true).build());

        // Staff assignments — Carter heads Blitz, assists Rush; Williams heads Rush; Dubois assists Blitz
        TeamStaff carterBlitz = teamStaffRepository.save(TeamStaff.builder()
                .user(coachCarter).team(blitz).role(TeamStaffRole.HEAD_COACH).build());
        TeamStaff carterRush = teamStaffRepository.save(TeamStaff.builder()
                .user(coachCarter).team(rush).role(TeamStaffRole.ASSISTANT_COACH).build());
        TeamStaff williamsRush = teamStaffRepository.save(TeamStaff.builder()
                .user(coachWilliams).team(rush).role(TeamStaffRole.HEAD_COACH).build());
        TeamStaff duboisBlitz = teamStaffRepository.save(TeamStaff.builder()
                .user(coachDubois).team(blitz).role(TeamStaffRole.ASSISTANT_COACH).build());

        // ── Player Users ────────────────────────────────────────
        User uJaylen = createPlayerUser("player.james@dtached.com", "Jaylen", "James", encoded);
        User uArjun = createPlayerUser("player.singh@dtached.com", "Arjun", "Singh", encoded);
        User uDavid = createPlayerUser("player.chen@dtached.com", "David", "Chen", encoded);
        User uMarcus = createPlayerUser("player.brown@dtached.com", "Marcus", "Brown", encoded);
        User uEtienne = createPlayerUser("player.roy@dtached.com", "Etienne", "Roy", encoded);
        User uTyler = createPlayerUser("player.wilson@dtached.com", "Tyler", "Wilson", encoded);
        User uLuc = createPlayerUser("player.tremblay@dtached.com", "Luc", "Tremblay", encoded);
        User uDarius = createPlayerUser("player.jackson@dtached.com", "Darius", "Jackson", encoded);

        // User with NO account type — tests AccountTypeSelection screen
        userRepository.save(User.builder()
                .email("new.user@dtached.com").passwordHash(encoded)
                .firstName("New").lastName("User").role(UserRole.PLAYER)
                .accountType(null).emailConfirmed(true).build());

        // ── Players on Teams ────────────────────────────────────
        Player jaylen = savePlayer(uJaylen, blitz, "QB", 7, "ON_TEAM", "ACTIVE", "Montreal", "QC", "2008-03-15");
        Player arjun = savePlayer(uArjun, blitz, "WR", 11, "ON_TEAM", "ACTIVE", "Montreal", "QC", "2009-07-02");
        Player david = savePlayer(uDavid, blitz, "DB", 22, "ON_TEAM", "ACTIVE", "Laval", "QC", "2008-11-20");
        Player marcus = savePlayer(uMarcus, blitz, "RB", 3, "ON_TEAM", "ACTIVE", "Longueuil", "QC", "2010-01-05");
        Player etienne = savePlayer(uEtienne, rush, "WR", 88, "ON_TEAM", "ACTIVE", "Ottawa", "ON", "2009-06-17");
        Player tyler = savePlayer(uTyler, rush, "QB", 1, "ON_TEAM", "ACTIVE", "Ottawa", "ON", "2008-09-30");

        // Multi-team player: Luc on BOTH Blitz AND Rush
        Player lucBlitz = savePlayer(uLuc, blitz, "LB", 55, "ON_TEAM", "ACTIVE", "Montreal", "QC", "2009-04-12");
        Player lucRush = savePlayer(uLuc, rush, "LB", 56, "ON_TEAM", "ACTIVE", "Montreal", "QC", "2009-04-12");

        // Pending approval player
        Player darius = savePlayer(uDarius, blitz, "CB", null, "PENDING_JOIN", "PENDING_APPROVAL", "Brossard", "QC", "2010-08-22");

        // ── Player Cards ────────────────────────────────────────
        createCard(jaylen, "PC-001000", "PAID");
        createCard(arjun, "PC-001001", "PAID");
        createCard(david, "PC-001002", "PAID");
        createCard(marcus, "PC-001003", "PENDING");
        createCard(etienne, "PC-001004", "PAID");
        createCard(tyler, "PC-001005", "PAID");
        createCard(lucBlitz, "PC-001006", "PAID");
        createCard(lucRush, "PC-001007", "PENDING");

        // ── Divisions ───────────────────────────────────────────
        TeamDivision b14U = createDiv(blitz, "14U", "14U");
        TeamDivision b16U = createDiv(blitz, "16U", "16U");
        TeamDivision b18U = createDiv(blitz, "18U", "18U");
        TeamDivision bElite = createDiv(blitz, "Elite", "Élite");

        TeamDivision r14U = createDiv(rush, "14U", "14U");
        TeamDivision r16U = createDiv(rush, "16U", "16U");
        TeamDivision r18U = createDiv(rush, "18U", "18U");
        TeamDivision rElite = createDiv(rush, "Elite", "Élite");

        createDiv(titans, "14U", "14U");
        createDiv(titans, "16U", "16U");
        createDiv(titans, "18U", "18U");
        createDiv(titans, "Elite", "Élite");

        // ── Coach Division Scope ────────────────────────────────
        // Carter → all Blitz + all Rush
        for (TeamDivision d : new TeamDivision[]{b14U, b16U, b18U, bElite}) {
            coachDivisionScopeRepository.save(CoachDivisionScope.builder().teamStaff(carterBlitz).division(d).build());
        }
        for (TeamDivision d : new TeamDivision[]{r14U, r16U, r18U, rElite}) {
            coachDivisionScopeRepository.save(CoachDivisionScope.builder().teamStaff(carterRush).division(d).build());
        }
        // Williams → all Rush
        for (TeamDivision d : new TeamDivision[]{r14U, r16U, r18U, rElite}) {
            coachDivisionScopeRepository.save(CoachDivisionScope.builder().teamStaff(williamsRush).division(d).build());
        }
        // Dubois → only 14U + 16U of Blitz (division-scoped assistant)
        coachDivisionScopeRepository.save(CoachDivisionScope.builder().teamStaff(duboisBlitz).division(b14U).build());
        coachDivisionScopeRepository.save(CoachDivisionScope.builder().teamStaff(duboisBlitz).division(b16U).build());

        // ── Player Division Assignments ─────────────────────────
        assignDiv(jaylen, b16U, coachCarter);
        assignDiv(arjun, b16U, coachCarter);
        assignDiv(marcus, b16U, coachCarter);
        assignDiv(david, b18U, coachCarter);
        assignDiv(lucBlitz, bElite, coachCarter);
        assignDiv(etienne, r16U, coachWilliams);
        assignDiv(tyler, r16U, coachWilliams);
        assignDiv(lucRush, rElite, coachWilliams);

        // ── Direct Invite (example: coach sends invite to existing user) ──
        teamInviteRepository.save(TeamInvite.builder()
                .team(blitz).inviteCode("DIR-BLITZ-001")
                .email("new.user@dtached.com")
                .targetAccountType("PLAYER")
                .allowedDivisionIds(String.valueOf(b16U.getId()))
                .status("PENDING_ACCEPTANCE")
                .maxUses(1).createdBy(coachCarter).build());

        log.info("✅ Staging seed complete: 4 teams, 3 coaches, 8 players, 12 divisions.");
        log.info("📋 Test accounts (password: password123):");
        log.info("   admin@dtached.com        — ADMIN");
        log.info("   coach.carter@dtached.com  — COACH (Blitz HC + Rush Asst)");
        log.info("   coach.williams@dtached.com — COACH (Rush HC)");
        log.info("   coach.dubois@dtached.com  — COACH (Blitz Asst, 14U/16U only)");
        log.info("   player.james@dtached.com  — PLAYER (Blitz QB, 16U)");
        log.info("   player.tremblay@dtached.com — PLAYER (multi-team: Blitz + Rush)");
        log.info("   new.user@dtached.com      — No accountType (has pending direct invite)");
        log.info("📨 Division invite codes (auto-generated per division):");
        log.info("   Blitz 16U Player: {}", b16U.getPlayerInviteCode());
        log.info("   Blitz 16U Coach:  {}", b16U.getCoachInviteCode());
        log.info("   Rush 16U Player:  {}", r16U.getPlayerInviteCode());
        log.info("   Rush 16U Coach:   {}", r16U.getCoachInviteCode());
        log.info("📩 Direct invite: DIR-BLITZ-001 (pending for new.user@dtached.com)");
    }

    // ── Helpers ──────────────────────────────────────────────

    private boolean isStagingProfile() {
        String[] profiles = System.getProperty("spring.profiles.active", "").split(",");
        for (String p : profiles) {
            if (p.trim().equalsIgnoreCase("staging")) return true;
        }
        // Fallback: check env var
        String envProfiles = System.getenv("SPRING_PROFILES_ACTIVE");
        if (envProfiles != null) {
            for (String p : envProfiles.split(",")) {
                if (p.trim().equalsIgnoreCase("staging")) return true;
            }
        }
        return false;
    }

    private User createPlayerUser(String email, String first, String last, String hash) {
        return userRepository.save(User.builder()
                .email(email).passwordHash(hash)
                .firstName(first).lastName(last).role(UserRole.PLAYER)
                .accountType(AccountType.PLAYER).emailConfirmed(true).build());
    }

    private Player savePlayer(User user, Team team, String pos, Integer number,
                              String status, String membershipStatus,
                              String city, String province, String dob) {
        return playerRepository.save(Player.builder()
                .user(user).team(team)
                .firstName(user.getFirstName()).lastName(user.getLastName())
                .position(pos).number(number).dob(dob).gender("M")
                .status(status).membershipStatus(membershipStatus)
                .city(city).provinceState(province).build());
    }

    private void createCard(Player player, String cardNum, String paymentStatus) {
        playerCardRepository.save(PlayerCard.builder()
                .player(player).cardNumber(cardNum).status("ACTIVE").paymentStatus(paymentStatus).build());
    }

    private TeamDivision createDiv(Team team, String name, String nameFr) {
        TeamDivision div = TeamDivision.builder()
                .team(team).name(name).nameFr(nameFr).status("ACTIVE").build();
        div.generateInviteCodes(team.getTeamTag());
        return teamDivisionRepository.save(div);
    }

    private void assignDiv(Player player, TeamDivision division, User approvedBy) {
        playerDivisionAssignmentRepository.save(PlayerDivisionAssignment.builder()
                .player(player).division(division)
                .status(DivisionAssignmentStatus.ACTIVE).approvedBy(approvedBy).build());
    }
}
