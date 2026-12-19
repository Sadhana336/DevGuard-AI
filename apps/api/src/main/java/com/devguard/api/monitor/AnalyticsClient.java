package com.devguard.api.monitor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.io.IOException;

import com.devguard.api.common.AnalyticsUnavailableException;
import jakarta.annotation.PreDestroy;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.http.MediaType;

@Component
public class AnalyticsClient implements AutoCloseable {
    private final RestClient client;
    private final CloseableHttpClient httpClient;
    private final String serviceKey;

    public AnalyticsClient(@Value("${analytics.service-url:http://127.0.0.1:8001}") String serviceUrl,
            @Value("${analytics.service-key:}") String serviceKey) {
        URI destination = URI.create(serviceUrl);
        boolean loopbackHttp = "http".equalsIgnoreCase(destination.getScheme())
                && destination.getHost() != null
                && (destination.getHost().equalsIgnoreCase("localhost")
                    || destination.getHost().equals("127.0.0.1")
                    || destination.getHost().equals("::1"));
        boolean validHttps = "https".equalsIgnoreCase(destination.getScheme()) && destination.getHost() != null;
        if (!validHttps && !loopbackHttp)
            throw new IllegalStateException("Analytics service must use HTTPS unless it is bound to loopback.");
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(Timeout.ofSeconds(2))
                .setConnectionRequestTimeout(Timeout.ofSeconds(2))
                .setResponseTimeout(Timeout.ofSeconds(10))
                .setRedirectsEnabled(false)
                .build();
        this.httpClient = HttpClients.custom().setDefaultRequestConfig(requestConfig)
                .disableAutomaticRetries().build();
        HttpComponentsClientHttpRequestFactory requestFactory =
                new HttpComponentsClientHttpRequestFactory(httpClient);
        this.client = org.springframework.web.client.RestClient.builder().requestFactory(requestFactory)
                .baseUrl(serviceUrl).build();
        this.serviceKey = serviceKey;
    }

    @Override
    @PreDestroy
    public void close() {
        try {
            httpClient.close();
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to close analytics HTTP client.");
        }
    }

    public AnalyticsResponse analyze(UUID monitorId, Instant from, Instant to, List<AnalyticsCheck> checks) {
        if (serviceKey == null || serviceKey.length() < 32) throw new AnalyticsUnavailableException();
        if (checks.size() > 50_000) throw new com.devguard.api.common.BadRequestException(
                "The selected range contains too many checks; choose a shorter range.");
        try {
            byte[] payload = serialize(new AnalyticsRequest(monitorId, from, to, checks));
            AnalyticsResponse response = client.post().uri("/internal/v1/analyze")
                    .header("X-DevGuard-Internal-Key", serviceKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve().body(AnalyticsResponse.class);
            if (response == null || !monitorId.equals(response.monitorId())) throw new AnalyticsUnavailableException();
            return response;
        } catch (AnalyticsUnavailableException exception) {
            throw exception;
        } catch (Exception exception) {
            // Never log or echo internal request/response details; the payload is derived from private project history.
            throw new AnalyticsUnavailableException();
        }
    }

    private byte[] serialize(AnalyticsRequest request) {
        StringBuilder json = new StringBuilder(128 + request.checks().size() * 100);
        json.append("{\"monitorId\":\"").append(request.monitorId())
                .append("\",\"from\":\"").append(request.from())
                .append("\",\"to\":\"").append(request.to())
                .append("\",\"checks\":[");
        for (int index = 0; index < request.checks().size(); index++) {
            if (index > 0) json.append(',');
            AnalyticsCheck check = request.checks().get(index);
            json.append("{\"checkedAt\":\"").append(check.checkedAt())
                    .append("\",\"httpStatus\":").append(check.httpStatus() == null ? "null" : check.httpStatus())
                    .append(",\"successful\":").append(check.successful())
                    .append(",\"responseTimeMillis\":").append(check.responseTimeMillis()).append('}');
        }
        return json.append("]}").toString().getBytes(StandardCharsets.UTF_8);
    }
}
