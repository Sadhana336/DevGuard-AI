package com.devguard.api.monitor;

import java.time.Instant;

/** Minimal historical observation sent to the isolated analytics process. */
public record AnalyticsCheck(Instant checkedAt, Integer httpStatus, boolean successful, long responseTimeMillis) { }
