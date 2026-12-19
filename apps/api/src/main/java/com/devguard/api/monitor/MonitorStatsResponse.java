package com.devguard.api.monitor;

import java.time.Instant;
import java.util.UUID;

public record MonitorStatsResponse(UUID monitorId, long checks, double uptimePercent,
                                   double averageLatencyMillis, long p95LatencyMillis,
                                   Instant latestCheckAt) { }
