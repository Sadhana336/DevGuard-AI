package com.devguard.api.monitor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AnalyticsRequest(UUID monitorId, Instant from, Instant to, List<AnalyticsCheck> checks) { }
