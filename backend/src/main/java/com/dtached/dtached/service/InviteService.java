package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class InviteService {

    private final TeamInviteRepository teamInviteRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final TeamRequestRepository teamRequestRepository;

    /**
     * Coach sends an invite to a specific email for their team.
     */
    @Transactional
    public TeamInvite sendInvite(String coachEmail, Long teamId, String playerEmail) {
        User coach = userRepository.findByEmail(coachEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        TeamStaff staff = teamStaffRepository.findByUserId(coach.getId())
                .stream()
                .filter(s -> s.getTeam().getId().equals(teamId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));

        Team team = staff.getTeam();
        if (!"APPROVED".equals(team.getStatus())) {
            throw new IllegalStateException("Team must be approved before sending invites");
        }

        String code = "INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        TeamInvite invite = teamInviteRepository.save(TeamInvite.builder()
                .team(team)
                .inviteCode(code)
                .email(playerEmail != null ? playerEmail.trim().toLowerCase() : null)
                .status("PENDING")
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build());

        log.info("[INVITE] Code: {} | Team: {} | Email: {}", code, team.getName(), playerEmail);

        return invite;
    }

    /**
     * Player accepts an invite code — creates a PENDING request for admin approval.
     * If player is already on a team, creates a TRANSFER request instead.
     */
    @Transactional
    public String acceptInvite(String playerEmail, String code) {
        Team targetTeam = null;
        
        // 1. Try dynamic single-use invite
        java.util.Optional<TeamInvite> optInvite = teamInviteRepository.findByInviteCode(code);
        if (optInvite.isPresent()) {
            TeamInvite invite = optInvite.get();
            if (!"PENDING".equals(invite.getStatus())) {
                throw new IllegalStateException("This invite has already been " + invite.getStatus().toLowerCase());
            }
            if (invite.getExpiresAt() != null && invite.getExpiresAt().isBefore(LocalDateTime.now())) {
                invite.setStatus("EXPIRED");
                teamInviteRepository.save(invite);
                throw new IllegalStateException("This invite has expired");
            }
            if (invite.getEmail() != null && !invite.getEmail().equalsIgnoreCase(playerEmail)) {
                throw new IllegalStateException("This invite is not for your email");
            }
            targetTeam = invite.getTeam();
            
            invite.setStatus("USED");
            teamInviteRepository.save(invite);
        } else {
            // 2. Try static player invite code (on team record)
            targetTeam = teamRepository.findByInviteCode(code.toUpperCase().trim())
                    .orElseThrow(() -> new RuntimeException("Invalid invite code"));
        }

        User user = userRepository.findByEmail(playerEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("You need a player profile first. Register as a player."));

        // Check roster lock
        if (Boolean.TRUE.equals(targetTeam.getRosterLocked())) {
            throw new IllegalStateException("This team's roster is locked. No new players can join.");
        }

        // Determine if this is a JOIN or TRANSFER
        boolean isTransfer = player.getTeam() != null;
        String requestType = isTransfer ? "TRANSFER" : "JOIN";

        TeamRequest request = TeamRequest.builder()
                .team(targetTeam)
                .player(player)
                .fromTeam(isTransfer ? player.getTeam() : null)
                .direction("PLAYER_TO_TEAM")
                .requestType(requestType)
                .status("PENDING")
                .build();

        teamRequestRepository.save(request);

        if (isTransfer) {
            player.setStatus("PENDING_TRANSFER");
            playerRepository.save(player);
        }

        optInvite.ifPresent(inv -> {
            inv.setStatus("USED");
            teamInviteRepository.save(inv);
        });

        return "Request submitted for " + targetTeam.getName() + ". Awaiting coach approval.";
    }

    /**
     * Get all invites for a team (coach view).
     */
    public List<TeamInvite> getTeamInvites(String coachEmail, Long teamId) {
        User coach = userRepository.findByEmail(coachEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        teamStaffRepository.findByUserId(coach.getId())
                .stream()
                .filter(s -> s.getTeam().getId().equals(teamId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));

        return teamInviteRepository.findByTeamId(teamId);
    }
    /**
     * Coach revokes/cancels a pending invite.
     */
    @Transactional
    public void revokeInvite(String coachEmail, Long teamId, Long inviteId) {
        User coach = userRepository.findByEmail(coachEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        teamStaffRepository.findByUserId(coach.getId())
                .stream()
                .filter(s -> s.getTeam().getId().equals(teamId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));

        TeamInvite invite = teamInviteRepository.findById(inviteId)
                .orElseThrow(() -> new RuntimeException("Invite not found"));

        if (!invite.getTeam().getId().equals(teamId)) {
            throw new RuntimeException("This invite does not belong to your team");
        }
        if (!"PENDING".equals(invite.getStatus())) {
            throw new IllegalStateException("Only pending invites can be revoked");
        }

        invite.setStatus("REVOKED");
        teamInviteRepository.save(invite);
    }
}
