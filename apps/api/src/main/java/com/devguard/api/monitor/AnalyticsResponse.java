package com.devguard.api.monitor;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AnalyticsResponse(UUID monitorId, Instant from, Instant to, String dataStatus, String anomalyDataStatus, long checks,
        Long successfulChecks, Double availabilityPercent, Double failureRatePercent,
        Long latencySampleCount, Double averageLatencyMillis, Long minimumLatencyMillis,
        Long maximumLatencyMillis, Double p50LatencyMillis, Double p95LatencyMillis, Double p99LatencyMillis,
        Map<String, Long> statusCodeDistribution, List<AnalyticsBucket> buckets,
        List<AnalyticsAnomaly> anomalies, List<String> incidentExplanations) {
    public record AnalyticsBucket(Instant start, long checks, Long successfulChecks,
            Double availabilityPercent, Double averageLatencyMillis) { }
    public record AnalyticsAnomaly(Instant detectedAt, String metric, String severity,
            double observedValue, double baselineValue, String explanation) { }
}
