package com.dtached.service;

import com.dtached.dto.*;
import com.dtached.mapper.EventMapper;
import com.dtached.model.*;
import com.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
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
    private final EventMapper eventMapper;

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
        LocalDate startDate = LocalDate.parse((String) body.get("startDate"));
        LocalDate endDate = LocalDate.parse((String) body.get("endDate"));
        LocalDate registrationDeadline = body.get("registrationDeadline") != null
                ? LocalDate.parse((String) body.get("registrationDeadline")) : null;

        validateEventDates(startDate, endDate, registrationDeadline);

        TournamentEvent event = TournamentEvent.builder()
                .name((String) body.get("name"))
                .nameFr((String) body.get("nameFr"))
                .description((String) body.get("description"))
                .descriptionFr((String) body.get("descriptionFr"))
                .location((String) body.get("location"))
                .address((String) body.get("address"))
                .city((String) body.get("city"))
                .provinceState((String) body.get("provinceState"))
                .startDate(startDate)
                .endDate(endDate)
                .registrationDeadline(registrationDeadline)
                .format((String) body.getOrDefault("format", "7v7"))
                .status((String) body.getOrDefault("status", "DRAFT"))
                .eventType((String) body.getOrDefault("eventType", "TOURNAMENT"))
                .maxTeams(body.get("maxTeams") != null ? ((Number) body.get("maxTeams")).intValue() : null)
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

        // Resolve merged date values so validation reflects the post-update state.
        LocalDate startDate = body.containsKey("startDate")
                ? LocalDate.parse((String) body.get("startDate")) : event.getStartDate();
        LocalDate endDate = body.containsKey("endDate")
                ? LocalDate.parse((String) body.get("endDate")) : event.getEndDate();
        LocalDate registrationDeadline = body.containsKey("registrationDeadline")
                ? (body.get("registrationDeadline") != null ? LocalDate.parse((String) body.get("registrationDeadline")) : null)
                : event.getRegistrationDeadline();

        validateEventDates(startDate, endDate, registrationDeadline);

        if (body.containsKey("name")) event.setName((String) body.get("name"));
        if (body.containsKey("nameFr")) event.setNameFr((String) body.get("nameFr"));
        if (body.containsKey("description")) event.setDescription((String) body.get("description"));
        if (body.containsKey("descriptionFr")) event.setDescriptionFr((String) body.get("descriptionFr"));
        if (body.containsKey("location")) event.setLocation((String) body.get("location"));
        if (body.containsKey("address")) event.setAddress((String) body.get("address"));
        if (body.containsKey("city")) event.setCity((String) body.get("city"));
        if (body.containsKey("provinceState")) event.setProvinceState((String) body.get("provinceState"));
        event.setStartDate(startDate);
        event.setEndDate(endDate);
        event.setRegistrationDeadline(registrationDeadline);
        if (body.containsKey("format")) event.setFormat((String) body.get("format"));
        if (body.containsKey("status")) event.setStatus((String) body.get("status"));
        if (body.containsKey("eventType")) event.setEventType((String) body.get("eventType"));
        if (body.containsKey("maxTeams")) event.setMaxTeams(body.get("maxTeams") != null ? ((Number) body.get("maxTeams")).intValue() : null);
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

    // ========== TEAM REGISTRATIONS (moved to EventRegistrationService) ==========

    // ========== PLAYER REGISTRATIONS (moved to EventRegistrationService) ==========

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

    // ========== VALIDATION ==========

    /**
     * Validates event date constraints:
     * <ul>
     *   <li>startDate must not be after endDate (single-day events are allowed)</li>
     *   <li>registrationDeadline, when present, must not be after startDate</li>
     * </ul>
     * All comparisons use Canada/Eastern timezone context.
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

}
