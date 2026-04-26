package com.dtached.player.application.service;

import com.dtached.player.api.request.UpdateProfileRequest;
import com.dtached.player.api.response.UserProfileDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.media.application.service.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.dtached.auth.application.service.UserService;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final UserService userService;
    private final PlayerRepository playerRepository;
    private final StorageService storageService;
    private final MinorPrivacyService minorPrivacyService;

    public UserProfileDTO getProfile(String email) {
        User user = userService.findByEmail(email);

        UserProfileDTO.UserProfileDTOBuilder builder = UserProfileDTO.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .role(user.getRole() != null ? user.getRole().name() : null)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .photoUrl(user.getPhotoUrl())
                .emailConfirmed(user.getEmailConfirmed())
                .notifyTeamRequests(Boolean.TRUE.equals(user.getNotifyTeamRequests()))
                .notifyMatchUpdates(Boolean.TRUE.equals(user.getNotifyMatchUpdates()))
                .notifyEventEligibility(Boolean.TRUE.equals(user.getNotifyEventEligibility()))
                .notifyRosterLocks(Boolean.TRUE.equals(user.getNotifyRosterLocks()))
                .hasPlayerProfile(false);

        // Attach player data if linked
        playerRepository.findFirstByUserId(user.getId()).ifPresent(player -> {
            builder.playerId(player.getId())
                    .position(player.getPosition())
                    .height(player.getHeight())
                    .weight(player.getWeight())
                    .city(player.getCity())
                    .province(player.getProvinceState())
                    .jerseyNumber(player.getNumber())
                    .status(player.getStatus())
                    .teamName(player.getTeam() != null ? player.getTeam().getName() : null)
                    .dob(player.getDob())
                    .gender(player.getGender())
                    .isVerified(player.getIsVerified())
                    .hasPlayerProfile(true)
                    .bio(player.getBio())
                    .videoUrl(player.getVideoUrl())
                    .preferredDivision(player.getPreferredDivision())
                    .graduationYear(player.getGraduationYear())
                    .teamHistory(player.getTeamHistory())
                    .awards(player.getAwards())
                    .scoutingSlug(player.getScoutingSlug())
                    .cardPhotoUrl(player.getCardPhotoUrl());
        });

        return builder.build();
    }

    @Transactional
    public UserProfileDTO updateProfile(String email, UpdateProfileRequest request) {
        User user = userService.findByEmail(email);

        // Update user fields
        if (request.getFirstName() != null) user.setFirstName(request.getFirstName().trim());
        if (request.getLastName() != null) user.setLastName(request.getLastName().trim());
        if (request.getPhotoUrl() != null) {
            // Only delete old photo if the URL is actually changing
            if (!request.getPhotoUrl().equals(user.getPhotoUrl())) {
                deleteOldBucketFile(user.getPhotoUrl());
            }
            user.setPhotoUrl(request.getPhotoUrl());
        }
        if (request.getNotifyTeamRequests() != null) user.setNotifyTeamRequests(request.getNotifyTeamRequests());
        if (request.getNotifyMatchUpdates() != null) user.setNotifyMatchUpdates(request.getNotifyMatchUpdates());
        if (request.getNotifyEventEligibility() != null) user.setNotifyEventEligibility(request.getNotifyEventEligibility());
        if (request.getNotifyRosterLocks() != null) user.setNotifyRosterLocks(request.getNotifyRosterLocks());
        userRepository.save(user);

        // Find or create player record (auto-create for PLAYER role)
        Player player = playerRepository.findFirstByUserId(user.getId()).orElse(null);
        if (player == null && user.getRole() == UserRole.PLAYER) {
            player = Player.builder()
                    .user(user)
                    .firstName(user.getFirstName())
                    .lastName(user.getLastName())
                    .status("FREE_AGENT")
                    .isVerified(false)
                    .build();
        }

        if (player != null) {
            if (request.getFirstName() != null) player.setFirstName(request.getFirstName().trim());
            if (request.getLastName() != null) player.setLastName(request.getLastName().trim());
            if (request.getPosition() != null) player.setPosition(request.getPosition());
            if (request.getHeight() != null) player.setHeight(request.getHeight());
            if (request.getWeight() != null) player.setWeight(request.getWeight());
            if (request.getPhotoUrl() != null) {
                if (!request.getPhotoUrl().equals(player.getPhotoUrl())) {
                    deleteOldBucketFile(player.getPhotoUrl());
                }
                player.setPhotoUrl(request.getPhotoUrl());
            }
            if (request.getCardPhotoUrl() != null) {
                if (!request.getCardPhotoUrl().equals(player.getCardPhotoUrl())) {
                    deleteOldBucketFile(player.getCardPhotoUrl());
                }
                player.setCardPhotoUrl(request.getCardPhotoUrl());
            }
            if (request.getCity() != null) player.setCity(request.getCity());
            if (request.getProvince() != null) player.setProvinceState(request.getProvince());
            if (request.getJerseyNumber() != null) player.setNumber(request.getJerseyNumber());
            String previousDob = player.getDob();
            if (request.getDob() != null) player.setDob(request.getDob());
            if (request.getGender() != null) player.setGender(request.getGender());
            if (request.getBio() != null) player.setBio(request.getBio());
            if (request.getVideoUrl() != null) player.setVideoUrl(request.getVideoUrl());
            if (request.getPreferredDivision() != null) player.setPreferredDivision(request.getPreferredDivision());
            if (request.getGraduationYear() != null) player.setGraduationYear(request.getGraduationYear());
            if (request.getTeamHistory() != null) player.setTeamHistory(request.getTeamHistory());
            if (request.getAwards() != null) player.setAwards(request.getAwards());
            playerRepository.save(player);

            // D.6 (#766): re-evaluate minor-safety privacy defaults whenever
            // DOB is set or changed (covers the onboarding wizard's first
            // save AND later DOB corrections). Best-effort — exceptions are
            // swallowed inside the service.
            if (request.getDob() != null && !request.getDob().equals(previousDob)) {
                minorPrivacyService.enforceMinorDefaults(player);
            }
        }

        return getProfile(email);
    }

    /**
     * Delete an old bucket file when it's being replaced.
     * Extracts the S3 key from URLs like /api/files/photos/uuid.jpg
     */
    private void deleteOldBucketFile(String url) {
        if (url != null && url.contains("/api/files/")) {
            String key = url.substring(url.indexOf("/api/files/") + "/api/files/".length());
            storageService.deleteFile(key);
        }
    }
}
