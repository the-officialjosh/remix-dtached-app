package com.dtached.dtached.config;

import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.TeamStaffRole;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
@Profile({"dev", "local", "test"})
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Database already has users, skipping seed.");
            return;
        }

        log.info("Seeding minimal data...");

        // --- Admin ---
        userRepository.save(User.builder()
                .email("admin@dtached.com").passwordHash(passwordEncoder.encode("password123"))
                .firstName("Admin").lastName("Dtached").role(UserRole.ADMIN).emailConfirmed(true).build());

        // --- Coach for the Dtached team ---
        User coach = userRepository.save(User.builder()
                .email("coach@dtached.com").passwordHash(passwordEncoder.encode("password123"))
                .firstName("Coach").lastName("Dtached").role(UserRole.COACH).emailConfirmed(true).build());

        // --- Staff ---
        userRepository.save(User.builder()
                .email("staff@dtached.com").passwordHash(passwordEncoder.encode("password123"))
                .firstName("Staff").lastName("Dtached").role(UserRole.STAFF).emailConfirmed(true).build());

        // --- Team: Dtached ---
        Team dtached = teamRepository.save(Team.builder()
                .name("Dtached").type("7v7").division("Elite").status("APPROVED")
                .inviteCode("DTCH2026").teamTag("DTCH0001")
                .city("Montréal").provinceState("QC")
                .bio("The official Dtached football program.")
                .gp(0).wins(0).losses(0).ties(0).pts(0).pf(0).pa(0).pd(0).build());

        // --- Assign coach to team ---
        teamStaffRepository.save(TeamStaff.builder().user(coach).team(dtached).role(TeamStaffRole.HEAD_COACH).build());

        log.info("Seeded: 1 admin, 1 coach, 1 staff, 1 team (Dtached).");
    }
}
