package com.dtached.uniform.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.media.application.service.StorageService;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.uniform.api.dto.request.SaveUniformDraftRequest;
import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.dto.response.UniformTemplateResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformFileService;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestFile;
import com.dtached.uniform.domain.enums.UniformFileKind;
import com.dtached.uniform.infrastructure.repository.UniformTemplateRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coach/uniform-requests")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CoachUniformRequestController {

    private final UniformRequestService service;
    private final UniformFileService fileService;
    private final UniformRequestMapper mapper;
    private final UniformTemplateRepository templateRepo;
    private final UserService userService;
    private final TeamAuthorizationHelper teamAuthHelper;
    private final StorageService storage;

    @GetMapping("/templates")
    public ResponseEntity<List<UniformTemplateResponse>> templates() {
        return ResponseEntity.ok(
                mapper.toTemplateResponseList(templateRepo.findByActiveTrueOrderByDisplayOrderAsc()));
    }

    @PostMapping("/teams/{teamId}/draft")
    public ResponseEntity<UniformRequestResponse> openDraft(@PathVariable Long teamId, Authentication auth) {
        teamAuthHelper.requireHeadCoach(auth.getName(), teamId);
        UniformRequest draft = service.getOrCreateDraft(teamId);
        return ResponseEntity.ok(mapper.toResponse(draft));
    }

    /**
     * "My uniform orders" — all non-DRAFT requests for a team, newest first
     * regardless of current status (pending, quoted, paid, delivered,
     * cancelled). Coaches land here from the team dashboard.
     */
    @GetMapping("/teams/{teamId}/history")
    public ResponseEntity<List<UniformRequestResponse>> teamHistory(
            @PathVariable Long teamId, Authentication auth) {
        teamAuthHelper.requireStaffMember(auth.getName(), teamId);
        return ResponseEntity.ok(mapper.toResponseList(service.listHistoryForTeam(teamId)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UniformRequestResponse> get(@PathVariable Long id, Authentication auth) {
        UniformRequest req = service.getById(id);
        teamAuthHelper.requireStaffMember(auth.getName(), req.getTeam().getId());
        return ResponseEntity.ok(mapper.toResponse(req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UniformRequestResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SaveUniformDraftRequest body,
            Authentication auth) {
        UniformRequest req = service.getById(id);
        teamAuthHelper.requireHeadCoach(auth.getName(), req.getTeam().getId());
        return ResponseEntity.ok(mapper.toResponse(service.updateDraft(id, body)));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<UniformRequestResponse> submit(@PathVariable Long id, Authentication auth) {
        UniformRequest req = service.getById(id);
        teamAuthHelper.requireHeadCoach(auth.getName(), req.getTeam().getId());
        User user = userService.findByEmail(auth.getName());
        return ResponseEntity.ok(mapper.toResponse(service.submit(id, user.getId())));
    }

    @PostMapping("/{id}/files")
    public ResponseEntity<Map<String, Object>> uploadFile(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam("kind") UniformFileKind kind,
            Authentication auth) throws IOException {
        UniformRequest req = service.getById(id);
        teamAuthHelper.requireHeadCoach(auth.getName(), req.getTeam().getId());
        UniformRequestFile saved = fileService.attachFile(id, file, kind);
        return ResponseEntity.ok(Map.of(
                "id", saved.getId(),
                "downloadUrl", storage.getPresignedUrl(saved.getStorageKey())));
    }

    @DeleteMapping("/{id}/files/{fileId}")
    public ResponseEntity<Void> deleteFile(
            @PathVariable Long id,
            @PathVariable Long fileId,
            Authentication auth) {
        UniformRequest req = service.getById(id);
        teamAuthHelper.requireHeadCoach(auth.getName(), req.getTeam().getId());
        fileService.removeFile(id, fileId);
        return ResponseEntity.noContent().build();
    }
}
