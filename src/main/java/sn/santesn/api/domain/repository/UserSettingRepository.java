package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.UserSetting;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserSettingRepository extends JpaRepository<UserSetting, Integer>, JpaSpecificationExecutor<UserSetting> {

    Optional<UserSetting> findByUserId(Integer userId);
}
