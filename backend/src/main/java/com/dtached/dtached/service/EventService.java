package com.dtached.dtached.service;

import com.dtached.dtached.dto.*;
import com.dtached.dtached.mapper.EventMapper;
import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final EventRegistrationRepository registrationRepository;
    private final FieldRepository fieldRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final EventPackageRepository packageRepository;
    private final PlayerEventRegistrationRepository playerRegRepository;
    private final PlayerRepository playerRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final EventRegistrationPlayerRepository eventRegPlayerRepository;
    private final EventMapper eventMapper;
    private final EmailService emailService;

    // ========== EVENTS ==========

    public List<EventDTO> getAllEvents() {
        return eventMapper.toEventDTOList(eventRepository.findAllByOrderByStartDateDesc());
    }

    @Cacheable("publishedEvents")
    public List<EventDTO> getPublishedEvents() {
        return eventMapper.toEventDTOList(eventRepository.findByStatusOrderByStartDateAsc("PUBLISHED"));
    }

    public Map<String, Object> getEvent(Long id) {
        TournamentEvent event = eventRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Event not found"));
        Map<String, Object> map = new LinkedHashMap<>();
        EventDTO dto = eventMapper.toEventDTO(event);
        // Flatten DTO fields into map so we can add sub-collections
        map.put("id", dto.getId());
        map.put("name", dto.getName());
        map.put("nameFr", dto.getNameFr());
        map.put("description", dto.getDescription());
        map.put("descriptionFr", dto.getDescriptionFr());
        map.put("location", dto.getLocation());
        map.put("address", dto.getAddress());
        map.put("city", dto.getCity());
        map.put("provinceState", dto.getProvinceState());
        map.put("startDate", dto.getStartDate());
        map.put("endDate", dto.getEndDate());
        map.put("registrationDeadline", dto.getRegistrationDeadline());
        map.put("format", dto.getFormat());
        map.put("status", dto.getStatus());
        map.put("eventType", dto.getEventType());
        map.put("maxTeams", dto.getMaxTeams());
        map.put("entryFee", dto.getEntryFee());
        map.put("bannerUrl", dto.getBannerUrl());
        map.put("requiredFields", dto.getRequiredFields());
        map.put("createdAt", dto.getCreatedAt());
        map.put("divisions", eventMapper.toDivisionDTOList(divisionRepository.findByEventId(id)));
        map.put("fields", eventMapper.toFieldDTOList(fieldRepository.findByEventId(id)));
        map.put("registrations", eventMapper.toRegistrationDTOList(registrationRepository.findByEventId(id)));
        map.put("packages", eventMapper.toPackageDTOList(packageRepository.findByEventIdOrderBySortOrderAsc(id)));
        map.put("playerRegistrations", eventMapper.toPlayerRegDTOList(playerRegRepository.findByEventId(id)));
        map.put("registeredTeams", registrationRepository.countByEventId(id));
        map.put("registeredPlayers", playerRegRepository.countByEventId(id));
        return map;
    }

    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public EventDTO createEvent(Map<String, Object> body) {
        TournamentEvent event = TournamentEvent.builder()
                .name((String) body.get("name"))
                .nameFr((String) body.get("nameFr"))
                .description((String) body.get("description"))
                .descriptionFr((String) body.get("descriptionFr"))
                .location((String) body.get("location"))
                .address((String) body.get("address"))
                .city((String) body.get("city"))
                .provinceState((String) body.get("provinceState"))
                .startDate(java.time.LocalDate.parse((String) body.get("startDate")))
                .endDate(java.time.LocalDate.parse((String) body.get("endDate")))
                .registrationDeadline(body.get("registrationDeadline") != null
                        ? java.time.LocalDate.parse((String) body.get("registrationDeadline")) : null)
                .format((String) body.getOrDefault("format", "7v7"))
                .status((String) body.getOrDefault("status", "DRAFT"))
                .eventType((String) body.getOrDefault("eventType", "TOURNAMENT"))
                .maxTeams(body.get("maxTeams") != null ? ((Number) body.get("maxTeams")).intValue() : null)
                .entryFee(body.get("entryFee") != null
                        ? new java.math.BigDecimal(body.get("entryFee").toString()) : null)
                .bannerUrl((String) body.get("bannerUrl"))
                .requiredFields((String) body.get("requiredFields"))
                .build();
        return eventMapper.toEventDTO(eventRepository.save(event));
    }

    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public EventDTO updateEvent(Long id, Map<String, Object> body) {
        TournamentEvent event = eventRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Event not found"));

        if (body.containsKey("name")) event.setName((String) body.get("name"));
        if (body.containsKey("nameFr")) event.setNameFr((String) body.get("nameFr"));
        if (body.containsKey("description")) event.setDescription((String) body.get("description"));
        if (body.containsKey("descriptionFr")) event.setDescriptionFr((String) body.get("descriptionFr"));
        if (body.containsKey("location")) event.setLocation((String) body.get("location"));
        if (body.containsKey("address")) event.setAddress((String) body.get("address"));
        if (body.containsKey("city")) event.setCity((String) body.get("city"));
        if (body.containsKey("provinceState")) event.setProvinceState((String) body.get("provinceState"));
        if (body.containsKey("startDate")) event.setStartDate(java.time.LocalDate.parse((String) body.get("startDate")));
        if (body.containsKey("endDate")) event.setEndDate(java.time.LocalDate.parse((String) body.get("endDate")));
        if (body.containsKey("registrationDeadline")) event.setRegistrationDeadline(
                body.get("registrationDeadline") != null ? java.time.LocalDate.parse((String) body.get("registrationDeadline")) : null);
        if (body.containsKey("format")) event.setFormat((String) body.get("format"));
        if (body.containsKey("status")) event.setStatus((String) body.get("status"));
        if (body.containsKey("eventType")) event.setEventType((String) body.get("eventType"));
        if (body.containsKey("maxTeams")) event.setMaxTeams(body.get("maxTeams") != null ? ((Number) body.get("maxTeams")).intValue() : null);
        if (body.containsKey("entryFee")) event.setEntryFee(body.get("entryFee") != null
                ? new java.math.BigDecimal(body.get("entryFee").toString()) : null);
        if (body.containsKey("bannerUrl")) event.setBannerUrl((String) body.get("bannerUrl"));
        if (body.containsKey("requiredFields")) event.setRequiredFields((String) body.get("requiredFields"));

        return eventMapper.toEventDTO(eventRepository.save(event));
    }

    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public void deleteEvent(Long id) {
        eventRepository.deleteById(id);
    }

    // ========== DIVISIONS ==========

    @Transactional
    public EventDivisionDTO addDivision(Long eventId, Map<String, Object> body) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));
        EventDivision div = EventDivision.builder()
                .event(event)
                .name((String) body.get("name"))
                .nameFr((String) body.get("nameFr"))
                .ageGroup((String) body.get("ageGroup"))
                .maxTeams(body.get("maxTeams") != null ? ((Number) body.get("maxTeams")).intValue() : null)
                .format((String) body.get("format"))
                .build();
        return eventMapper.toDivisionDTO(divisionRepository.save(div));
    }

    @Transactional
    public void deleteDivision(Long divisionId) {
        divisionRepository.deleteById(divisionId);
    }

    // ========== TEAM REGISTRATIONS ==========

    @Transactional
    public EventRegistrationDTO registerTeam(Long eventId, String coachEmail, Map<String, Object> body) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));

        if (!"PUBLISHED".equals(event.getStatus())) {
            throw new RuntimeException("Event is not open for registration");
        }

        if (event.getRegistrationDeadline() != null && java.time.LocalDate.now().isAfter(event.getRegistrationDeadline())) {
            throw new IllegalStateException("Registration deadline has passed for this event");
        }

        Long teamId = ((Number) body.get("teamId")).longValue();
        Team team = requireManagedTeam(coachEmail, teamId);

        registrationRepository.findByEventIdAndTeamId(eventId, teamId).ifPresent(r -> {
            throw new RuntimeException("Team is already registered for this event");
        });

        if (event.getMaxTeams() != null) {
            long current = registrationRepository.countByEventId(eventId);
            if (current >= event.getMaxTeams()) {
                throw new RuntimeException("Event has reached maximum team capacity");
            }
        }

        Long divisionId = body.get("divisionId") != null ? ((Number) body.get("divisionId")).longValue() : null;
        EventDivision division = divisionId != null ? divisionRepository.findById(divisionId).orElse(null) : null;

        // Package-based pricing (flat team fee)
        Long packageId = body.get("packageId") != null ? ((Number) body.get("packageId")).longValue() : null;
        EventPackage selectedPackage = null;
        if (packageId != null) {
            selectedPackage = packageRepository.findById(packageId)
                    .orElseThrow(() -> new RuntimeException("Package not found"));
            if (!"TEAM".equals(selectedPackage.getScope())) {
                throw new RuntimeException("Selected package is not a team package");
            }
            if (!selectedPackage.getEvent().getId().equals(eventId)) {
                throw new RuntimeException("Package does not belong to this event");
            }
        }

        // Legacy slot count (kept for backward compatibility)
        Integer slotCount = body.get("slotCount") != null ? ((Number) body.get("slotCount")).intValue() : 0;

        List<?> assignedRaw = (List<?>) body.get("assignedPlayers");
        List<Long> assignedPlayers = assignedRaw != null ? assignedRaw.stream().map(n -> ((Number) n).longValue()).collect(Collectors.toList()) : List.of();

        EventRegistration reg = EventRegistration.builder()
                .event(event)
                .division(division)
                .team(team)
                .selectedPackage(selectedPackage)
                .status("PENDING")
                .paymentStatus("UNPAID")
                .purchasedSlots(slotCount)
                .notes((String) body.get("notes"))
                .build();

        List<EventRegistrationPlayer> players = new ArrayList<>();
        for (Long pid : assignedPlayers) {
            Player p = playerRepository.findById(pid).orElse(null);
            if (p != null) {
                players.add(EventRegistrationPlayer.builder()
                        .eventRegistration(reg)
                        .player(p)
                        .build());
            }
        }
        reg.setRegistrationPlayers(players);

        return eventMapper.toRegistrationDTO(registrationRepository.save(reg));
    }

    @SuppressWarnings("unused") // event/team fetched for existence validation
    @Transactional
    public EventRegistrationDTO updateTeamRegistration(Long eventId, String coachEmail, Map<String, Object> body) {
        eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));

        Long teamId = ((Number) body.get("teamId")).longValue();
        requireManagedTeam(coachEmail, teamId);

        EventRegistration reg = registrationRepository.findByEventIdAndTeamId(eventId, teamId)
                .orElseThrow(() -> new RuntimeException("Registration not found for this event and team"));

        // Package-based pricing update
        Long packageId = body.get("packageId") != null ? ((Number) body.get("packageId")).longValue() : null;
        if (packageId != null) {
            EventPackage selectedPackage = packageRepository.findById(packageId)
                    .orElseThrow(() -> new RuntimeException("Package not found"));
            if (!"TEAM".equals(selectedPackage.getScope())) {
                throw new RuntimeException("Selected package is not a team package");
            }
            reg.setSelectedPackage(selectedPackage);
        }

        if (body.containsKey("notes")) {
            reg.setNotes((String) body.get("notes"));
        }

        List<?> assignedRaw = (List<?>) body.get("assignedPlayers");
        List<Long> assignedPlayers = assignedRaw != null ? assignedRaw.stream().map(n -> ((Number) n).longValue()).collect(Collectors.toList()) : List.of();

        reg.getRegistrationPlayers().clear();

        for (Long pid : assignedPlayers) {
            Player p = playerRepository.findById(pid).orElse(null);
            if (p != null) {
                reg.getRegistrationPlayers().add(EventRegistrationPlayer.builder()
                        .eventRegistration(reg)
                        .player(p)
                        .build());
            }
        }

        return eventMapper.toRegistrationDTO(registrationRepository.save(reg));
    }

    @Transactional
    public EventRegistrationDTO updateRegistrationStatus(Long registrationId, String status) {
        EventRegistration reg = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new RuntimeException("Registration not found"));
        reg.setStatus(status);
        return eventMapper.toRegistrationDTO(registrationRepository.save(reg));
    }

    // ========== PLAYER REGISTRATIONS ==========

    @Transactional
    public PlayerEventRegDTO registerPlayer(Long eventId, String email, Map<String, Object> body) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));

        if (!"PUBLISHED".equals(event.getStatus())) {
            throw new RuntimeException("Event is not open for registration");
        }

        if (event.getRegistrationDeadline() != null && java.time.LocalDate.now().isAfter(event.getRegistrationDeadline())) {
            throw new IllegalStateException("Registration deadline has passed for this event");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        playerRegRepository.findByEventIdAndUserId(eventId, user.getId()).ifPresent(r -> {
            throw new RuntimeException("You are already registered for this event");
        });

        Player player = playerRepository.findFirstByUserId(user.getId()).orElse(null);

        Long divisionId = body.get("divisionId") != null ? ((Number) body.get("divisionId")).longValue() : null;
        EventDivision division = divisionId != null ? divisionRepository.findById(divisionId).orElse(null) : null;

        Long packageId = body.get("packageId") != null ? ((Number) body.get("packageId")).longValue() : null;
        EventPackage pkg = packageId != null ? packageRepository.findById(packageId).orElse(null) : null;

        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .event(event)
                .player(player)
                .user(user)
                .division(division)
                .eventPackage(pkg)
                .status("PENDING")
                .jerseySize((String) body.get("jerseySize"))
                .shortsSize((String) body.get("shortsSize"))
                .teamName((String) body.get("teamName"))
                .category((String) body.get("category"))
                .hasTeam(body.get("hasTeam") != null ? (Boolean) body.get("hasTeam") : false)
                .videoUrl((String) body.get("videoUrl"))
                .paymentStatus("TEAM_MANAGED")
                .notes((String) body.get("notes"))
                .build();

        return eventMapper.toPlayerRegDTO(playerRegRepository.save(reg));
    }

    @Transactional
    public PlayerEventRegDTO updatePlayerRegStatus(Long regId, String status) {
        PlayerEventRegistration reg = playerRegRepository.findById(regId)
                .orElseThrow(() -> new RuntimeException("Registration not found"));
        reg.setStatus(status);
        PlayerEventRegDTO dto = eventMapper.toPlayerRegDTO(playerRegRepository.save(reg));

        // Send notification email to the player
        try {
            User user = reg.getUser();
            if (user != null && user.getEmail() != null) {
                String firstName = user.getFirstName() != null ? user.getFirstName() : user.getEmail();
                String eventName = reg.getEvent() != null ? reg.getEvent().getName() : "the event";
                boolean hasTeam = Boolean.TRUE.equals(reg.getHasTeam());
                emailService.sendPlayerRegistrationNotice(user.getEmail(), firstName, eventName, hasTeam);
            }
        } catch (Exception e) {
            // Log but don't fail the status update if email fails
            log.warn("Failed to send player registration notice email for reg {}: {}", regId, e.getMessage());
        }

        return dto;
    }

    public List<EventRegistrationDTO> getTeamRegistrations(Long teamId, String email) {
        requireManagedTeam(email, teamId);
        return eventMapper.toRegistrationDTOList(registrationRepository.findByTeamId(teamId));
    }

    /**
     * Get registrations for the current user — both direct player registrations
     * and team registrations where the player was assigned by a coach.
     * Returns List<Object> because it mixes PlayerEventRegDTO and Map for team-assigned entries.
     */
    public List<Object> getMyRegistrations(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) return List.of();

        // 1. Direct individual player registrations (self-registered)
        List<Object> results = new ArrayList<>(
            eventMapper.toPlayerRegDTOList(playerRegRepository.findByUserId(user.getId()))
        );

        // 2. Team registrations where this player is assigned by a coach
        Player player = playerRepository.findFirstByUserId(user.getId()).orElse(null);
        if (player != null) {
            Set<Long> directEventIds = playerRegRepository.findByUserId(user.getId()).stream()
                .map(r -> r.getEvent().getId())
                .collect(Collectors.toSet());

            List<EventRegistrationPlayer> teamAssignments = eventRegPlayerRepository.findByPlayerId(player.getId());
            for (EventRegistrationPlayer erp : teamAssignments) {
                EventRegistration teamReg = erp.getEventRegistration();
                // Avoid duplicates if player also self-registered for same event
                if (teamReg != null && !directEventIds.contains(teamReg.getEvent().getId())) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", teamReg.getId());
                    m.put("eventId", teamReg.getEvent().getId());
                    m.put("eventName", teamReg.getEvent().getName());
                    m.put("divisionId", teamReg.getDivision() != null ? teamReg.getDivision().getId() : null);
                    m.put("divisionName", teamReg.getDivision() != null ? teamReg.getDivision().getName() : null);
                    m.put("teamName", teamReg.getTeam() != null ? teamReg.getTeam().getName() : null);
                    m.put("status", teamReg.getStatus());
                    m.put("paymentStatus", Boolean.TRUE.equals(erp.getCardCoveragePurchased()) ? "COVERED" : "TEAM_MANAGED");
                    m.put("packageName", "Team Entry");
                    m.put("registeredAt", teamReg.getRegisteredAt() != null ? teamReg.getRegisteredAt().toString() : null);
                    m.put("registeredVia", "TEAM");
                    directEventIds.add(teamReg.getEvent().getId());
                    results.add(m);
                }
            }
        }

        return results;
    }

    // ========== PACKAGES ==========

    public List<EventPackageDTO> getPackages(Long eventId) {
        return eventMapper.toPackageDTOList(packageRepository.findByEventIdOrderBySortOrderAsc(eventId));
    }

    public List<EventPackageDTO> getTeamPackages(Long eventId) {
        return eventMapper.toPackageDTOList(packageRepository.findByEventIdAndScopeOrderBySortOrderAsc(eventId, "TEAM"));
    }

    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public EventPackageDTO addPackage(Long eventId, Map<String, Object> body) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));
        EventPackage pkg = EventPackage.builder()
                .event(event)
                .name((String) body.get("name"))
                .nameFr((String) body.get("nameFr"))
                .price(new java.math.BigDecimal(body.get("price").toString()))
                .description((String) body.get("description"))
                .descriptionFr((String) body.get("descriptionFr"))
                .includes((String) body.get("includes"))
                .scope(body.get("scope") != null ? (String) body.get("scope") : "PLAYER")
                .isDefault(body.get("isDefault") != null ? (Boolean) body.get("isDefault") : false)
                .sortOrder(body.get("sortOrder") != null ? ((Number) body.get("sortOrder")).intValue() : 0)
                .build();
        return eventMapper.toPackageDTO(packageRepository.save(pkg));
    }

    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public void deletePackage(Long packageId) {
        packageRepository.deleteById(packageId);
    }

    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public EventPackageDTO updatePackage(Long packageId, Map<String, Object> body) {
        EventPackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> new RuntimeException("Package not found"));
        if (body.containsKey("name")) pkg.setName((String) body.get("name"));
        if (body.containsKey("nameFr")) pkg.setNameFr((String) body.get("nameFr"));
        if (body.containsKey("price")) pkg.setPrice(new java.math.BigDecimal(body.get("price").toString()));
        if (body.containsKey("description")) pkg.setDescription((String) body.get("description"));
        if (body.containsKey("descriptionFr")) pkg.setDescriptionFr((String) body.get("descriptionFr"));
        if (body.containsKey("includes")) pkg.setIncludes((String) body.get("includes"));
        if (body.containsKey("isDefault")) pkg.setIsDefault((Boolean) body.get("isDefault"));
        if (body.containsKey("sortOrder")) pkg.setSortOrder(((Number) body.get("sortOrder")).intValue());
        return eventMapper.toPackageDTO(packageRepository.save(pkg));
    }

    // ========== FIELDS ==========

    @Transactional
    public EventFieldDTO addField(Long eventId, Map<String, Object> body) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));
        Field field = Field.builder()
                .event(event)
                .name((String) body.get("name"))
                .location((String) body.get("location"))
                .capacity(body.get("capacity") != null ? ((Number) body.get("capacity")).intValue() : null)
                .surfaceType((String) body.getOrDefault("surfaceType", "GRASS"))
                .build();
        return eventMapper.toFieldDTO(fieldRepository.save(field));
    }

    @Transactional
    public void deleteField(Long fieldId) {
        fieldRepository.deleteById(fieldId);
    }

    // ========== HELPERS ==========

    private Team requireManagedTeam(String email, Long teamId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        if (user.getRole() == UserRole.ADMIN) {
            return team;
        }

        return teamStaffRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .map(staff -> staff.getTeam())
                .orElseThrow(() -> new AccessDeniedException("You are not authorized to manage this team"));
    }
}
