package com.devguard.api.monitor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitorCheckRepository extends JpaRepository<MonitorCheck, UUID> {
    List<MonitorCheck> findTop100ByMonitorIdOrderByCheckedAtDesc(UUID monitorId);
    Optional<MonitorCheck> findFirstByMonitorIdOrderByCheckedAtDesc(UUID monitorId);
}
