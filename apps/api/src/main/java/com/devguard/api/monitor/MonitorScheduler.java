package com.devguard.api.monitor;

import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MonitorScheduler {
    private final ApiMonitorRepository monitors;
    private final MonitorCheckRepository checks;
    private final MonitorService service;

    public MonitorScheduler(ApiMonitorRepository monitors, MonitorCheckRepository checks, MonitorService service) {
        this.monitors = monitors; this.checks = checks; this.service = service;
    }

    @Scheduled(fixedDelayString = "${MONITOR_SCHEDULER_DELAY_MS:15000}")
    public void runDueChecks() {
        Instant now = Instant.now();
        for (ApiMonitor monitor : monitors.findAllByEnabledTrue()) {
            var latest = checks.findFirstByMonitorIdOrderByCheckedAtDesc(monitor.getId());
            boolean due = latest.isEmpty() || !latest.get().getCheckedAt()
                    .plusSeconds(monitor.getIntervalSeconds()).isAfter(now);
            if (due) service.execute(monitor.getId());
        }
    }
}
