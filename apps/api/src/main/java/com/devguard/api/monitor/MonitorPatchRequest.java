package com.devguard.api.monitor;

import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MonitorPatchRequest(
        @Pattern(regexp = ".*\\S.*") @Size(max = 120) String name,
        @Pattern(regexp = ".*\\S.*") @Size(max = 2048) String url,
        MonitorMethod method,
        @Min(30) @Max(86400) Integer intervalSeconds,
        @Min(1000) @Max(30000) Integer timeoutMillis,
        @Size(max = 50) Map<String, String> headers,
        @Size(max = 50) Map<String, String> queryParameters,
        MonitorAuthType authType,
        @Size(max = 512) String authUsername,
        @Size(max = 2048) String authSecret,
        @Size(max = 32768) Map<String, Object> jsonBody,
        Boolean enabled) {
}
