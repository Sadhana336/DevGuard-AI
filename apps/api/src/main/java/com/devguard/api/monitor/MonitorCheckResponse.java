package com.devguard.api.monitor;

import java.time.Instant;
import java.util.UUID;

public record MonitorCheckResponse(UUID id, Integer httpStatus, boolean successful,
                                   long responseTimeMillis, String errorDetails, Instant checkedAt) {
    static MonitorCheckResponse from(MonitorCheck check) {
        return new MonitorCheckResponse(check.getId(), check.getHttpStatus(), check.isSuccessful(),
                check.getResponseTimeMillis(), check.getErrorDetails(), check.getCheckedAt());
    }
}
