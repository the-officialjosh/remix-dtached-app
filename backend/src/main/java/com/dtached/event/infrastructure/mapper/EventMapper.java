package com.dtached.event.infrastructure.mapper;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.event.domain.entity.Field;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.api.response.*;
import com.dtached.event.domain.entity.*;
import com.dtached.registration.api.response.EventRegistrationDTO;
import com.dtached.registration.api.response.PlayerEventRegDTO;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import org.mapstruct.*;

import java.util.ArrayList;
import java.util.List;

@Mapper(componentModel = "spring")
public interface EventMapper {

    // ─── TournamentEvent → EventDTO ───

    @Mapping(target = "startDate", expression = "java(e.getStartDate() != null ? e.getStartDate().toString() : null)")
    @Mapping(target = "endDate", expression = "java(e.getEndDate() != null ? e.getEndDate().toString() : null)")
    @Mapping(target = "registrationDeadline", expression = "java(e.getRegistrationDeadline() != null ? e.getRegistrationDeadline().toString() : null)")
    @Mapping(target = "createdAt", expression = "java(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)")
    EventDTO toEventDTO(TournamentEvent e);

    List<EventDTO> toEventDTOList(List<TournamentEvent> events);

    // ─── EventDivision → EventDivisionDTO ───

    @Mapping(source = "event.id", target = "eventId")
    EventDivisionDTO toDivisionDTO(EventDivision d);

    List<EventDivisionDTO> toDivisionDTOList(List<EventDivision> divisions);

    // ─── EventRegistration → EventRegistrationDTO ───

    @Mapping(source = "event.id", target = "eventId")
    @Mapping(source = "event.name", target = "eventName")
    @Mapping(source = "division.id", target = "divisionId")
    @Mapping(source = "division.name", target = "divisionName")
    @Mapping(source = "team.id", target = "teamId")
    @Mapping(source = "team.name", target = "teamName")
    @Mapping(source = "selectedPackage.id", target = "packageId")
    @Mapping(source = "selectedPackage.name", target = "packageName")
    @Mapping(source = "selectedPackage.price", target = "packagePrice")
    @Mapping(source = "paymentStatus", target = "paymentStatus")
    @Mapping(target = "registeredAt", expression = "java(r.getRegisteredAt() != null ? r.getRegisteredAt().toString() : null)")
    @Mapping(target = "assignedPlayers", expression = "java(extractAssignedPlayers(r))")
    EventRegistrationDTO toRegistrationDTO(EventRegistration r);

    List<EventRegistrationDTO> toRegistrationDTOList(List<EventRegistration> registrations);

    // ─── EventPackage → EventPackageDTO ───

    @Mapping(source = "event.id", target = "eventId")
    EventPackageDTO toPackageDTO(EventPackage p);

    List<EventPackageDTO> toPackageDTOList(List<EventPackage> packages);

    // ─── PlayerEventRegistration → PlayerEventRegDTO ───

    @Mapping(source = "event.id", target = "eventId")
    @Mapping(source = "event.name", target = "eventName")
    @Mapping(source = "user.id", target = "userId")
    @Mapping(target = "userName", expression = "java(r.getUser() != null ? r.getUser().getFirstName() + \" \" + r.getUser().getLastName() : null)")
    @Mapping(source = "division.id", target = "divisionId")
    @Mapping(source = "division.name", target = "divisionName")
    @Mapping(source = "eventPackage.id", target = "packageId")
    @Mapping(source = "eventPackage.name", target = "packageName")
    @Mapping(target = "registeredAt", expression = "java(r.getRegisteredAt() != null ? r.getRegisteredAt().toString() : null)")
    PlayerEventRegDTO toPlayerRegDTO(PlayerEventRegistration r);

    List<PlayerEventRegDTO> toPlayerRegDTOList(List<PlayerEventRegistration> registrations);

    // ─── Field → EventFieldDTO ───

    EventFieldDTO toFieldDTO(Field f);

    List<EventFieldDTO> toFieldDTOList(List<Field> fields);

    // ─── Helper methods for EventRegistration assigned/covered players ───

    default List<Long> extractAssignedPlayers(EventRegistration r) {
        if (r.getRegistrationPlayers() == null) return List.of();
        List<Long> ids = new ArrayList<>();
        for (EventRegistrationPlayer p : r.getRegistrationPlayers()) {
            ids.add(p.getPlayer().getId());
        }
        return ids;
    }

}
