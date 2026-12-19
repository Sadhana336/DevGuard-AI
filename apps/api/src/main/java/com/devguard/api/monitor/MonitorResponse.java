package com.devguard.api.monitor;

import java.time.Instant;
import java.util.UUID;

public record MonitorResponse(UUID id, UUID projectId, String name, String url, String method,
                              int intervalSeconds, int timeoutMillis, boolean enabled,
                              Instant sslExpiresAt, Instant createdAt, Instant updatedAt) {
    static MonitorResponse from(ApiMonitor monitor) {
        return new MonitorResponse(monitor.getId(), monitor.getProject().getId(), monitor.getName(), monitor.getUrl(),
                monitor.getMethod(), monitor.getIntervalSeconds(), monitor.getTimeoutMillis(), monitor.isEnabled(),
                monitor.getSslExpiresAt(), monitor.getCreatedAt(), monitor.getUpdatedAt());
    }
}
