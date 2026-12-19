package com.devguard.api.monitor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiMonitorRepository extends JpaRepository<ApiMonitor, UUID> {
    List<ApiMonitor> findAllByProjectIdOrderByCreatedAtDesc(UUID projectId);
    List<ApiMonitor> findAllByEnabledTrue();
    Optional<ApiMonitor> findByIdAndProjectId(UUID id, UUID projectId);
}
