package com.dtached.event.application.service;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.event.domain.entity.Field;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.FieldRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.event.api.request.*;
import com.dtached.event.api.response.*;
import com.dtached.audit.application.service.AuditService;
import com.dtached.event.infrastructure.mapper.EventMapper;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.registration.api.request.PlayerRegistrationRequest;
import com.dtached.registration.api.request.TeamRegistrationRequest;
import com.dtached.registration.api.response.EventRegistrationDTO;
import com.dtached.registration.api.response.PlayerEventRegDTO;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.event.domain.entity.*;
import com.dtached.event.infrastructure.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final EventRegistrationRepository registrationRepository;
    private final FieldRepository fieldRepository;
    private final EventPackageRepository packageRepository;
    private final PlayerEventRegistrationRepository playerRegRepository;
    private final PaymentRepository paymentRepository;
    private final AuditService auditService;
    private final EventMapper eventMapper;

    // ========== EVENTS ==========

    public List<EventDTO> getAllEvents() {
        return eventMapper.toEventDTOList(eventRepository.findAllByOrderByStartDateDesc());
    }

    @Cacheable("publishedEvents")
    public List<EventDTO> getPublishedEvents() {
        return eventMapper.toEventDTOList(eventRepository.findByStatusOrderByStartDateAsc("PUBLISHED"));
    }

    @Cacheable(value = "events", key = "#id")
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

    // New event has no prior cache entry in "events", so only the list cache needs eviction.
    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public EventDTO createEvent(CreateEventRequest request) {
        validateEventDates(request.getStartDate(), request.getEndDate(), request.getRegistrationDeadline());

        TournamentEvent event = TournamentEvent.builder()
                .name(request.getName())
                .nameFr(request.getNameFr())
                .description(request.getDescription())
                .descriptionFr(request.getDescriptionFr())
                .location(request.getLocation())
                .address(request.getAddress())
                .city(request.getCity())
                .provinceState(request.getProvinceState())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .registrationDeadline(request.getRegistrationDeadline())
                .format(request.getFormat() != null ? request.getFormat() : "7v7")
                .status(request.getStatus() != null ? request.getStatus() : "DRAFT")
                .eventType(request.getEventType() != null ? request.getEventType() : "TOURNAMENT")
                .maxTeams(request.getMaxTeams())
                .bannerUrl(request.getBannerUrl())
                .requiredFields(request.getRequiredFields())
                .build();
        return eventMapper.toEventDTO(eventRepository.save(event));
    }

    @Caching(evict = {
        @CacheEvict(value = "events", key = "#id"),
        @CacheEvict(value = "publishedEvents", allEntries = true)
    })
    @Transactional
    public EventDTO updateEvent(Long id, UpdateEventRequest request) {
        TournamentEvent event = eventRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Event not found"));

        // Resolve merged date values so validation reflects the post-update state.
        LocalDate startDate = request.getStartDate() != null ? request.getStartDate() : event.getStartDate();
        LocalDate endDate = request.getEndDate() != null ? request.getEndDate() : event.getEndDate();
        // registrationDeadline can be explicitly nulled out by the caller
        LocalDate registrationDeadline = request.getRegistrationDeadline() != null
                ? request.getRegistrationDeadline() : event.getRegistrationDeadline();

        validateEventDates(startDate, endDate, registrationDeadline);

        if (request.getName() != null && !request.getName().isBlank()) event.setName(request.getName());
        if (request.getNameFr() != null && !request.getNameFr().isBlank()) event.setNameFr(request.getNameFr());
        if (request.getDescription() != null && !request.getDescription().isBlank()) event.setDescription(request.getDescription());
        if (request.getDescriptionFr() != null && !request.getDescriptionFr().isBlank()) event.setDescriptionFr(request.getDescriptionFr());
        if (request.getLocation() != null && !request.getLocation().isBlank()) event.setLocation(request.getLocation());
        if (request.getAddress() != null && !request.getAddress().isBlank()) event.setAddress(request.getAddress());
        if (request.getCity() != null && !request.getCity().isBlank()) event.setCity(request.getCity());
        if (request.getProvinceState() != null && !request.getProvinceState().isBlank()) event.setProvinceState(request.getProvinceState());
        event.setStartDate(startDate);
        event.setEndDate(endDate);
        event.setRegistrationDeadline(registrationDeadline);
        if (request.getFormat() != null && !request.getFormat().isBlank()) event.setFormat(request.getFormat());
        if (request.getStatus() != null && !request.getStatus().isBlank()) event.setStatus(request.getStatus());
        if (request.getEventType() != null && !request.getEventType().isBlank()) event.setEventType(request.getEventType());
        if (request.getMaxTeams() != null) event.setMaxTeams(request.getMaxTeams());
        if (request.getBannerUrl() != null && !request.getBannerUrl().isBlank()) event.setBannerUrl(request.getBannerUrl());
        if (request.getRequiredFields() != null && !request.getRequiredFields().isBlank()) event.setRequiredFields(request.getRequiredFields());

        return eventMapper.toEventDTO(eventRepository.save(event));
    }

    @Caching(evict = {
        @CacheEvict(value = "events", key = "#id"),
        @CacheEvict(value = "publishedEvents", allEntries = true)
    })
    @Transactional
    public void deleteEvent(Long id) {
        eventRepository.deleteById(id);
    }

    // ========== DIVISIONS ==========

    @Transactional
    public EventDivisionDTO addDivision(Long eventId, AddDivisionRequest request) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));
        EventDivision div = EventDivision.builder()
                .event(event)
                .name(request.getName())
                .nameFr(request.getNameFr())
                .ageGroup(request.getAgeGroup())
                .maxTeams(request.getMaxTeams())
                .format(request.getFormat())
                .build();
        return eventMapper.toDivisionDTO(divisionRepository.save(div));
    }

    @Transactional
    public void deleteDivision(Long divisionId) {
        long teamRefs = registrationRepository.countByDivisionId(divisionId);
        long playerRefs = playerRegRepository.countByDivisionId(divisionId);
        long total = teamRefs + playerRefs;
        if (total > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Division has " + total + " registration(s); cannot delete.");
        }
        divisionRepository.deleteById(divisionId);
    }

    // ========== TEAM REGISTRATIONS (moved to EventRegistrationService) ==========

    // ========== PLAYER REGISTRATIONS (moved to EventRegistrationService) ==========

    // ========== PACKAGES ==========

    public List<EventPackageDTO> getPackages(Long eventId) {
        return eventMapper.toPackageDTOList(packageRepository.findByEventIdOrderBySortOrderAsc(eventId));
    }

    public List<EventPackageDTO> getTeamPackages(Long eventId) {
        return eventMapper.toPackageDTOList(packageRepository.findByEventIdAndScopeOrderBySortOrderAsc(eventId, "TEAM"));
    }

    @Caching(evict = {
        @CacheEvict(value = "events", key = "#eventId"),
        @CacheEvict(value = "publishedEvents", allEntries = true)
    })
    @Transactional
    public EventPackageDTO addPackage(Long eventId, AddPackageRequest request) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));
        EventPackage pkg = EventPackage.builder()
                .event(event)
                .name(request.getName())
                .nameFr(request.getNameFr())
                .price(request.getPrice())
                .description(request.getDescription())
                .descriptionFr(request.getDescriptionFr())
                .includes(request.getIncludes())
                .scope(request.getScope() != null ? request.getScope() : "PLAYER")
                .isDefault(request.getIsDefault() != null ? request.getIsDefault() : false)
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0)
                .build();
        return eventMapper.toPackageDTO(packageRepository.save(pkg));
    }

    // Only packageId is available at annotation evaluation time — the parent event ID
    // cannot be derived without a DB look-up, which is not feasible in a SpEL key
    // expression. Evicting the full publishedEvents list is therefore unavoidable.
    // The per-event "events" cache entry will expire naturally or be invalidated on
    // the next explicit event update/delete.
    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public void deletePackage(Long packageId) {
        List<Long> teamRegIds = registrationRepository.findIdsBySelectedPackageId(packageId);
        if (!teamRegIds.isEmpty()) {
            // Break payments → event_registrations FK before deleting registrations.
            // payments.event_registration_id has no ON DELETE action (V23), so
            // deleting a registration with linked payments would hit an FK
            // violation. Nulling the link preserves the payment row for
            // accounting / Stripe reconciliation.
            paymentRepository.detachFromRegistrations(teamRegIds);
            // Hard delete registrations. event_registration_players is cleaned
            // up by DB-level ON DELETE CASCADE (V16).
            registrationRepository.deleteByIdIn(teamRegIds);
        }
        int playerRegs = playerRegRepository.deleteByEventPackageId(packageId);
        packageRepository.deleteById(packageId);

        auditService.logAction("EVENT_PACKAGES", packageId, "DELETE", null, null,
                "Force-deleted package #" + packageId + " cascading "
                        + teamRegIds.size() + " team registration(s), "
                        + playerRegs + " player registration(s)");
    }

    // Same limitation as deletePackage: only packageId is available at annotation
    // evaluation time, so the parent eventId cannot be used as a SpEL key here.
    @CacheEvict(value = "publishedEvents", allEntries = true)
    @Transactional
    public EventPackageDTO updatePackage(Long packageId, UpdatePackageRequest request) {
        EventPackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> new RuntimeException("Package not found"));
        if (request.getName() != null) pkg.setName(request.getName());
        if (request.getNameFr() != null) pkg.setNameFr(request.getNameFr());
        if (request.getPrice() != null) pkg.setPrice(request.getPrice());
        if (request.getDescription() != null) pkg.setDescription(request.getDescription());
        if (request.getDescriptionFr() != null) pkg.setDescriptionFr(request.getDescriptionFr());
        if (request.getIncludes() != null) pkg.setIncludes(request.getIncludes());
        if (request.getIsDefault() != null) pkg.setIsDefault(request.getIsDefault());
        if (request.getSortOrder() != null) pkg.setSortOrder(request.getSortOrder());
        return eventMapper.toPackageDTO(packageRepository.save(pkg));
    }

    // ========== FIELDS ==========

    @Transactional
    public EventFieldDTO addField(Long eventId, AddFieldRequest request) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));
        Field field = Field.builder()
                .event(event)
                .name(request.getName())
                .location(request.getLocation())
                .capacity(request.getCapacity())
                .surfaceType(request.getSurfaceType() != null ? request.getSurfaceType() : "GRASS")
                .build();
        return eventMapper.toFieldDTO(fieldRepository.save(field));
    }

    @Transactional
    public void deleteField(Long fieldId) {
        fieldRepository.deleteById(fieldId);
    }

    // ========== VALIDATION ==========

    /**
     * Validates event date constraints:
     * <ul>
     *   <li>startDate must not be after endDate (single-day events are allowed)</li>
     *   <li>registrationDeadline, when present, must not be after startDate</li>
     * </ul>
     */
    void validateEventDates(LocalDate startDate, LocalDate endDate, LocalDate registrationDeadline) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "startDate (" + startDate + ") must be on or before endDate (" + endDate + ")");
        }
        if (registrationDeadline != null && startDate != null && registrationDeadline.isAfter(startDate)) {
            throw new IllegalArgumentException(
                    "registrationDeadline (" + registrationDeadline + ") must be on or before startDate (" + startDate + ")");
        }
    }

    /**
     * Load a {@link TournamentEvent} by id. Used by staff flows that need to
     * attach the event to another record (e.g. media association).
     * See {@link MediaService#findEventForUpload(Long)} for the admin-media
     * variant that works through {@link jakarta.persistence.EntityManager}.
     */
    @Transactional(readOnly = true)
    public TournamentEvent findById(Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));
    }

}
