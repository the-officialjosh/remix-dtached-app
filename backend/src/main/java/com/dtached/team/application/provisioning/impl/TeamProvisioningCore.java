package com.dtached.team.application.provisioning.impl;

import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.DivisionProvisioner;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.shared.util.TagGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import com.dtached.team.domain.event.TeamProvisioned;

/**
 * Transactional core of the team-provisioning pipeline.
 *
 * <p><b>Five collaborators</b> — deliberately narrow so that the
 * transaction holds only the writes that comprise the <i>team aggregate</i>:
 * team row, coach user row, head-coach staff link, default division.
 * Email / notification / audit all leave this layer via the published
 * {@code TeamProvisioned} event and run in their own listener classes
 * (see RFC B1 / #328).
 *
 * <p><b>Package-private by design</b> — the only supported entry point is
 * {@link com.dtached.team.application.provisioning.TeamProvisioningFacade}. Direct use from
 * controllers / other services would re-open the hole we are closing.
 *
 * <p><b>Transaction boundary</b> — the whole method runs in one transaction
 * so that either all of (team + coach user + staff row + default division)
 * persist, or none do. A partial write would leave a team without a coach
 * or a coach without a division — both user-visible failure modes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
class TeamProvisioningCore {

    private static final String TEMP_PASSWORD_CHARS =
            "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TEMP_PASSWORD_LENGTH = 12;
    private static final String DEFAULT_DIVISION_NAME = "Elite";

    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PasswordEncoder passwordEncoder;
    private final DivisionProvisioner divisionProvisioner;

    @Transactional
    public ProvisionedTeam persist(TeamProvisioningCommand command) {
        TeamDetails teamDetails = command.team();
        CoachDetails coachDetails = command.coach();

        guardAgainstDuplicateName(teamDetails.name());

        // 1. Resolve the coach user (either reuse existing or create new).
        CoachResolution coachResolution = resolveCoach(coachDetails);

        // 2. Persist the team with a generated tag.
        String teamTag = generateTeamTag();
        Team team = teamRepository.save(Team.builder()
                .name(teamDetails.name())
                .type(teamDetails.type() == null ? TeamDetails.DEFAULT_TYPE : teamDetails.type())
                .city(teamDetails.city())
                .provinceState(teamDetails.provinceState())
                .teamTag(teamTag)
                .status("APPROVED")
                .build());

        // 3. Default division — same transaction, see class Javadoc.
        TeamDivision defaultDivision = divisionProvisioner.createDefault(team.getId(), DEFAULT_DIVISION_NAME);

        // 4. Head-coach staff link.
        teamStaffRepository.save(TeamStaff.builder()
                .user(coachResolution.user())
                .team(team)
                .role(TeamStaffRole.HEAD_COACH)
                .build());

        log.info("[PROVISION] team={} tag={} coach={} divisionInvite={} source={}",
                team.getName(), teamTag, coachResolution.user().getEmail(),
                defaultDivision.getPlayerInviteCode(), command.context().source());

        return new ProvisionedTeam(
                team.getId(),
                team.getName(),
                teamTag,
                coachResolution.user().getId(),
                defaultDivision.getId(),
                defaultDivision.getPlayerInviteCode(),
                coachResolution.user().getEmail(),
                coachResolution.rawTempPassword(),
                coachResolution.newUser());
    }

    // ─── helpers ───

    private void guardAgainstDuplicateName(String trimmedName) {
        if (teamRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new IllegalArgumentException(
                    "A team with the name '" + trimmedName + "' already exists");
        }
    }

    private CoachResolution resolveCoach(CoachDetails coach) {
        String email = coach.email(); // already lowercased+trimmed by CoachDetails ctor
        boolean exists = userRepository.existsByEmail(email);
        if (exists) {
            User existing = userRepository.findByEmail(email)
                    .orElseThrow(() -> new IllegalStateException(
                            "User existed on check but was missing on lookup: " + email));
            // Promote a PLAYER to COACH; leave higher roles (COACH, ADMIN, etc.) untouched.
            if (existing.getRole() == UserRole.PLAYER || existing.getRole() == null) {
                existing.setRole(UserRole.COACH);
                userRepository.save(existing);
            }
            return new CoachResolution(existing, null, false);
        }

        String raw = generateTempPassword();
        String hashed = passwordEncoder.encode(raw);
        User fresh = userRepository.save(User.builder()
                .email(email)
                .passwordHash(hashed)
                .firstName(coach.firstNameOrDefault())
                .lastName(coach.lastNameOrEmpty())
                .role(UserRole.COACH)
                .emailConfirmed(true)
                .mustResetPassword(true)
                .build());
        return new CoachResolution(fresh, raw, true);
    }

    private static String generateTeamTag() {
        return ("DTX-" + TagGenerator.generate().substring(0, 6)).toUpperCase();
    }

    private static String generateTempPassword() {
        StringBuilder sb = new StringBuilder(TEMP_PASSWORD_LENGTH);
        for (int i = 0; i < TEMP_PASSWORD_LENGTH; i++) {
            sb.append(TEMP_PASSWORD_CHARS.charAt(RANDOM.nextInt(TEMP_PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }

    /** Tuple for {@link #resolveCoach}: resolved user + (only-if-new) raw password. */
    private record CoachResolution(User user, String rawTempPassword, boolean newUser) {}
}
