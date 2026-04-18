package com.dtached.media.infrastructure.scheduled;

import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.media.application.service.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Scheduled job to clean up orphaned files in the bucket.
 * Runs daily at 3 AM — deletes any bucket file not referenced by a DB record.
 *
 * IMPORTANT: Every model field that stores a bucket file URL must be included
 * in the referencedKeys collection below, otherwise files will be deleted.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OrphanedFileCleanupJob {

    private final StorageService storageService;
    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final EventRepository eventRepository;
    private final PlayerEventRegistrationRepository playerEventRegistrationRepository;

    @Scheduled(cron = "0 0 3 * * *") // Every day at 3:00 AM
    public void cleanupOrphanedFiles() {
        if (!storageService.isEnabled()) return;

        log.info("Starting orphaned file cleanup...");

        // 1. Collect ALL referenced file keys from the database
        //    Every URL field that stores bucket file references must be listed here.
        Set<String> referencedKeys = new HashSet<>();

        userRepository.findAll().forEach(user -> {
            extractKey(user.getPhotoUrl(), referencedKeys);
        });

        playerRepository.findAll().forEach(player -> {
            extractKey(player.getPhotoUrl(), referencedKeys);
            extractKey(player.getPlayerPhotoUrl(), referencedKeys);
            extractKey(player.getVideoUrl(), referencedKeys);
        });

        teamRepository.findAll().forEach(team -> {
            extractKey(team.getLogoUrl(), referencedKeys);
            extractKey(team.getBannerUrl(), referencedKeys);
        });

        eventRepository.findAll().forEach(event -> {
            extractKey(event.getBannerUrl(), referencedKeys);
        });

        playerEventRegistrationRepository.findAll().forEach(reg -> {
            extractKey(reg.getVideoUrl(), referencedKeys);
        });

        // 2. List all keys in the bucket
        List<String> allKeys = storageService.listAllKeys();

        // 3. Delete anything not referenced
        int deleted = 0;
        for (String key : allKeys) {
            if (!referencedKeys.contains(key)) {
                storageService.deleteFile(key);
                deleted++;
            }
        }

        log.info("Orphaned file cleanup complete: {} files deleted, {} files kept.",
                deleted, allKeys.size() - deleted);
    }

    private void extractKey(String url, Set<String> keys) {
        if (url != null && url.contains("/api/files/")) {
            keys.add(url.substring(url.indexOf("/api/files/") + "/api/files/".length()));
        }
    }
}
