package com.dtached.sponsor.infrastructure.repository;

import com.dtached.sponsor.domain.entity.Sponsor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SponsorRepository extends JpaRepository<Sponsor, Long> {

    /**
     * Active sponsors in alphabetical order — backs admin pickers and public
     * "our sponsors" listings. Soft-deleted rows are filtered by the
     * {@code @SQLRestriction} on {@link Sponsor}.
     */
    List<Sponsor> findAllByIsActiveTrueOrderByNameAsc();
}
