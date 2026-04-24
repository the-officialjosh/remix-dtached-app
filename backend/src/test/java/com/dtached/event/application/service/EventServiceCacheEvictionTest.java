package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.FieldRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.event.api.response.EventDTO;
import com.dtached.event.api.request.UpdateEventRequest;
import com.dtached.event.infrastructure.mapper.EventMapper;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.event.infrastructure.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Verifies granular @CacheEvict behaviour in EventService:
 * <ul>
 *   <li>updateEvent(id) evicts only that event's "events" cache entry — not other entries.</li>
 *   <li>updateEvent(id) always evicts the "publishedEvents" list cache.</li>
 *   <li>deleteEvent(id) evicts both the per-ID and list caches.</li>
 * </ul>
 *
 * Uses Spring's ConcurrentMapCacheManager (no Redis required).
 */
@SpringJUnitConfig
class EventServiceCacheEvictionTest {

    @TestConfiguration
    @EnableCaching
    @Import(EventService.class)
    static class Config {

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager("events", "publishedEvents");
        }

        @Bean EventRepository eventRepository()                   { return mock(EventRepository.class); }
        @Bean EventDivisionRepository divisionRepository()        { return mock(EventDivisionRepository.class); }
        @Bean EventRegistrationRepository registrationRepository() { return mock(EventRegistrationRepository.class); }
        @Bean FieldRepository fieldRepository()                   { return mock(FieldRepository.class); }
        @Bean EventPackageRepository packageRepository()          { return mock(EventPackageRepository.class); }
        @Bean PlayerEventRegistrationRepository playerRegRepository() { return mock(PlayerEventRegistrationRepository.class); }
        @Bean PaymentRepository paymentRepository()               { return mock(PaymentRepository.class); }
        @Bean AuditService auditService()                         { return mock(AuditService.class); }
        @Bean EventMapper eventMapper()                           { return mock(EventMapper.class); }
    }

    @Autowired private EventService eventService;
    @Autowired private CacheManager cacheManager;
    @Autowired private EventRepository eventRepository;
    @Autowired private EventMapper eventMapper;
    @Autowired private EventDivisionRepository divisionRepository;
    @Autowired private FieldRepository fieldRepository;
    @Autowired private EventRegistrationRepository registrationRepository;
    @Autowired private EventPackageRepository packageRepository;
    @Autowired private PlayerEventRegistrationRepository playerRegRepository;

    private static TournamentEvent buildEntity(Long id, String name) {
        return TournamentEvent.builder()
                .id(id)
                .name(name)
                .status("PUBLISHED")
                .startDate(LocalDate.of(2026, 7, 1))
                .endDate(LocalDate.of(2026, 7, 2))
                .format("7v7")
                .eventType("TOURNAMENT")
                .build();
    }

    private static EventDTO buildDTO(Long id, String name) {
        return EventDTO.builder()
                .id(id)
                .name(name)
                .status("PUBLISHED")
                .startDate("2026-07-01")
                .endDate("2026-07-02")
                .format("7v7")
                .eventType("TOURNAMENT")
                .build();
    }

    @BeforeEach
    void resetMocks() {
        reset(eventRepository, eventMapper, divisionRepository,
              fieldRepository, registrationRepository, packageRepository, playerRegRepository);
        // Clear caches before each test
        cacheManager.getCacheNames().forEach(n -> {
            Cache c = cacheManager.getCache(n);
            if (c != null) c.clear();
        });
    }

    /** Seed the "events" cache directly, bypassing the proxy, so we can test eviction isolation. */
    private void seedEventCache(Long id, Map<String, Object> payload) {
        Cache eventsCache = cacheManager.getCache("events");
        assertNotNull(eventsCache);
        eventsCache.put(id, payload);
    }

    /** Seed the "publishedEvents" cache with a dummy list. */
    private void seedPublishedEventsCache() {
        Cache publishedCache = cacheManager.getCache("publishedEvents");
        assertNotNull(publishedCache);
        // publishedEvents uses no key — Spring caches it under the SimpleKey.EMPTY key
        publishedCache.put(org.springframework.cache.interceptor.SimpleKey.EMPTY, List.of(buildDTO(1L, "List event")));
    }

    // ─── updateEvent: per-ID eviction ─────────────────────────────────────────────

    @Test
    void updateEvent_evictsOnlyTheTargetEntry_notSiblingEntries() {
        // Seed two distinct events in the "events" cache
        Map<String, Object> event1Payload = Map.of("id", 1L, "name", "Event One");
        Map<String, Object> event2Payload = Map.of("id", 2L, "name", "Event Two");
        seedEventCache(1L, event1Payload);
        seedEventCache(2L, event2Payload);

        // Configure mocks for the update of event 1
        TournamentEvent entity1 = buildEntity(1L, "Event One Updated");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(entity1));
        when(eventRepository.save(any())).thenReturn(entity1);
        when(eventMapper.toEventDTO(entity1)).thenReturn(buildDTO(1L, "Event One Updated"));

        UpdateEventRequest req = UpdateEventRequest.builder().name("Event One Updated").build();
        eventService.updateEvent(1L, req);

        Cache eventsCache = cacheManager.getCache("events");
        assertNotNull(eventsCache);

        // Event 1's cache entry must be gone
        assertNull(eventsCache.get(1L), "updateEvent should have evicted the 'events' entry for id=1");
        // Event 2's cache entry must still be present (no collateral eviction)
        assertNotNull(eventsCache.get(2L), "updateEvent(1) must NOT evict the 'events' entry for id=2");
    }

    @Test
    void updateEvent_alwaysEvictsPublishedEventsList() {
        seedPublishedEventsCache();

        TournamentEvent entity = buildEntity(1L, "Any Event");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(eventRepository.save(any())).thenReturn(entity);
        when(eventMapper.toEventDTO(entity)).thenReturn(buildDTO(1L, "Any Event"));

        eventService.updateEvent(1L, UpdateEventRequest.builder().name("Any Event").build());

        Cache publishedCache = cacheManager.getCache("publishedEvents");
        assertNotNull(publishedCache);
        assertNull(publishedCache.get(org.springframework.cache.interceptor.SimpleKey.EMPTY),
                "updateEvent must evict the publishedEvents list cache");
    }

    // ─── deleteEvent: per-ID + list eviction ───────────────────────────────────────

    @Test
    void deleteEvent_evictsPerIdEntry() {
        Map<String, Object> payload = Map.of("id", 5L, "name", "To Delete");
        seedEventCache(5L, payload);
        // Sibling entry must survive
        Map<String, Object> sibling = Map.of("id", 6L, "name", "Sibling");
        seedEventCache(6L, sibling);

        doNothing().when(eventRepository).deleteById(5L);

        eventService.deleteEvent(5L);

        Cache eventsCache = cacheManager.getCache("events");
        assertNotNull(eventsCache);
        assertNull(eventsCache.get(5L),   "deleteEvent must evict the 'events' entry for id=5");
        assertNotNull(eventsCache.get(6L), "deleteEvent(5) must NOT evict the 'events' entry for id=6");
    }

    @Test
    void deleteEvent_alsoEvictsPublishedEventsList() {
        seedPublishedEventsCache();
        doNothing().when(eventRepository).deleteById(3L);

        eventService.deleteEvent(3L);

        Cache publishedCache = cacheManager.getCache("publishedEvents");
        assertNotNull(publishedCache);
        assertNull(publishedCache.get(org.springframework.cache.interceptor.SimpleKey.EMPTY),
                "deleteEvent must evict the publishedEvents list cache");
    }

    // ─── getEvent: populates per-ID cache ──────────────────────────────────────────

    @Test
    void getEvent_populatesPerIdCache() {
        TournamentEvent entity = buildEntity(10L, "Cached Event");
        EventDTO dto = buildDTO(10L, "Cached Event");
        when(eventRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(eventMapper.toEventDTO(entity)).thenReturn(dto);
        when(divisionRepository.findByEventId(10L)).thenReturn(List.of());
        when(fieldRepository.findByEventId(10L)).thenReturn(List.of());
        when(registrationRepository.findByEventId(10L)).thenReturn(List.of());
        when(packageRepository.findByEventIdOrderBySortOrderAsc(10L)).thenReturn(List.of());
        when(playerRegRepository.findByEventId(10L)).thenReturn(List.of());
        when(eventMapper.toDivisionDTOList(any())).thenReturn(List.of());
        when(eventMapper.toFieldDTOList(any())).thenReturn(List.of());
        when(eventMapper.toRegistrationDTOList(any())).thenReturn(List.of());
        when(eventMapper.toPackageDTOList(any())).thenReturn(List.of());
        when(eventMapper.toPlayerRegDTOList(any())).thenReturn(List.of());
        when(registrationRepository.countByEventId(10L)).thenReturn(0L);
        when(playerRegRepository.countByEventId(10L)).thenReturn(0L);

        // First call — populates cache
        eventService.getEvent(10L);
        // Second call — should hit cache; repository is NOT called a second time
        eventService.getEvent(10L);

        verify(eventRepository, times(1)).findById(10L);

        Cache eventsCache = cacheManager.getCache("events");
        assertNotNull(eventsCache);
        assertNotNull(eventsCache.get(10L), "getEvent should have populated the 'events' cache for id=10");
    }
}
