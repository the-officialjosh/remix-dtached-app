package com.dtached.platform.infrastructure.repository;

import com.dtached.platform.domain.entity.PlatformSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlatformSettingRepository extends JpaRepository<PlatformSetting, String> {
    List<PlatformSetting> findBySettingKeyStartingWith(String prefix);
}
