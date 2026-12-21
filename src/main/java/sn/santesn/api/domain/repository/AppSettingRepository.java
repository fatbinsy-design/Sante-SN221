package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.AppSetting;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AppSettingRepository extends JpaRepository<AppSetting, Integer>, JpaSpecificationExecutor<AppSetting> {

    Optional<AppSetting> findByKey(String key);
}
