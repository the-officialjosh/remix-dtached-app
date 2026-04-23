package com.dtached.uniform.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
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
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/coach/uniform-requests")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CoachUniformRequestController {

    private final UniformRequestService service;
    private final UniformRequestMapper mapper;
    private final UniformTemplateRepository templateRepo;
    private final UserService userService;

    @GetMapping("/templates")
    public ResponseEntity<List<UniformTemplateResponse>> templates() {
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
    public ResponseEntity<UniformRequestResponse> submit(@PathVariable Long id, Authentication auth) {
        User user = userService.findByEmail(auth.getName());
        return ResponseEntity.ok(mapper.toResponse(service.submit(id, user.getId())));
    }
}
