package com.devguard.api.monitor;

import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MonitorRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 2048) String url,
        @NotNull MonitorMethod method,
        @Min(30) @Max(86400) int intervalSeconds,
        @Min(1000) @Max(30000) int timeoutMillis,
        @Size(max = 50) Map<@Size(max = 128) String, @Size(max = 4096) String> headers,
        @Size(max = 50) Map<@Size(max = 128) String, @Size(max = 2048) String> queryParameters,
        MonitorAuthType authType,
        @Size(max = 512) String authUsername,
        @Size(max = 2048) String authSecret,
        @Size(max = 32768) Map<@Size(max = 128) String, Object> jsonBody,
        Boolean enabled) {
}
