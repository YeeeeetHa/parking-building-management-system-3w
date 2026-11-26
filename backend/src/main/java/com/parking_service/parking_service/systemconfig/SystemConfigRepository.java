package com.parking_service.parking_service.systemconfig;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemConfigRepository extends JpaRepository<SystemConfig, String> {

    List<SystemConfig> findAllByOrderByConfigKeyAsc();
}
