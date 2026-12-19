package com.devguard.api.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

class AnalyticsClientTest {

    @Test
    void rejectsCleartextRemoteAnalyticsEndpoint() {
        assertThatThrownBy(() -> new AnalyticsClient("http://analytics.internal:8001", "x".repeat(32)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void sendsOnlyMinimalHistoryWithInternalKeyAndMapsResponse() throws Exception {
        UUID monitorId = UUID.randomUUID();
        Instant from = Instant.parse("2025-01-01T00:00:00Z");
        Instant to = Instant.parse("2025-01-02T00:00:00Z");
        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicReference<String> receivedKey = new AtomicReference<>();
        AtomicReference<String> contentLength = new AtomicReference<>();
        AtomicReference<String> transferEncoding = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/v1/analyze", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            receivedKey.set(exchange.getRequestHeaders().getFirst("X-DevGuard-Internal-Key"));
            contentLength.set(exchange.getRequestHeaders().getFirst("Content-Length"));
            transferEncoding.set(exchange.getRequestHeaders().getFirst("Transfer-Encoding"));
            byte[] response = ("""
                    {"monitorId":"%s","from":"2025-01-01T00:00:00Z","to":"2025-01-02T00:00:00Z",
                    "dataStatus":"available","anomalyDataStatus":"insufficient_history","checks":1,
                    "successfulChecks":1,"availabilityPercent":100.0,"failureRatePercent":0.0,
                    "latencySampleCount":1,"averageLatencyMillis":84.0,"minimumLatencyMillis":84,
                    "maximumLatencyMillis":84,"p50LatencyMillis":84.0,"p95LatencyMillis":84.0,
                    "p99LatencyMillis":84.0,"statusCodeDistribution":{"200":1},"buckets":[],
                    "anomalies":[],"incidentExplanations":[]}
                    """.formatted(monitorId)).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var body = exchange.getResponseBody()) { body.write(response); }
        });
        server.start();
        try {
            try (AnalyticsClient client = new AnalyticsClient(
                    "http://127.0.0.1:" + server.getAddress().getPort(), "a-local-integration-test-key-with-32-bytes")) {
                AnalyticsResponse result = client.analyze(monitorId, from, to,
                        List.of(new AnalyticsCheck(from.plusSeconds(10), 200, true, 84)));

                assertThat(result.monitorId()).isEqualTo(monitorId);
                assertThat(result.availabilityPercent()).isEqualTo(100.0);
                assertThat(result.p99LatencyMillis()).isEqualTo(84.0);
                assertThat(receivedKey.get()).isEqualTo("a-local-integration-test-key-with-32-bytes");
                assertThat(contentLength.get()).isNotBlank();
                assertThat(transferEncoding.get()).isNull();
                assertThat(requestBody.get()).contains("\"checkedAt\"", "\"responseTimeMillis\":84", monitorId.toString());
                assertThat(requestBody.get()).contains(
                        "\"from\":\"2025-01-01T00:00:00Z\"",
                        "\"checkedAt\":\"2025-01-01T00:00:10Z\"");
                assertThat(requestBody.get()).doesNotContain("url", "headers", "credentials", "requestBody", "password");
            }
        } finally {
            server.stop(0);
        }
    }
}
