package com.mentorx.api.feature.system.repository;

import com.mentorx.api.feature.system.entity.PlatformSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PlatformSettingRepository extends JpaRepository<PlatformSetting, String> {
    List<PlatformSetting> findAllByKeyIn(Collection<String> keys);
}
