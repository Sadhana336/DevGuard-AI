package com.devguard.api.monitor;

import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.devguard.api.common.BadRequestException;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.InMemoryDnsResolver;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import org.apache.hc.core5.http.io.support.ClassicRequestBuilder;
import org.springframework.stereotype.Component;

@Component
public class MonitorHttpClient {
    private static final int MAX_RESPONSE_BYTES = 1_048_576;
    private final PublicDestinationResolver destinations;
    private final ThreadPoolExecutor requests = new ThreadPoolExecutor(8, 8, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(32), runnable -> {
                Thread thread = new Thread(runnable, "devguard-monitor-http");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    public MonitorHttpClient(PublicDestinationResolver destinations) { this.destinations = destinations; }

    public HttpCheckResult execute(ApiMonitor monitor, MonitorRequest config) {
        long started = System.nanoTime();
        FutureTask<HttpCheckResult> task = new FutureTask<>(() -> executeRequest(monitor, config));
        try {
            requests.execute(task);
            return task.get(monitor.getTimeoutMillis() + 500L, TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            task.cancel(true);
            return new HttpCheckResult(null, false, elapsedMillis(started), "Request timed out.", null);
        } catch (RejectedExecutionException exception) {
            return new HttpCheckResult(null, false, elapsedMillis(started), "Monitor concurrency limit reached.", null);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            task.cancel(true);
            return new HttpCheckResult(null, false, elapsedMillis(started), "Request interrupted.", null);
        } catch (ExecutionException exception) {
            return new HttpCheckResult(null, false, elapsedMillis(started), "Connection failed.", null);
        }
    }

    @jakarta.annotation.PreDestroy
    void shutdown() { requests.shutdownNow(); }

    private HttpCheckResult executeRequest(ApiMonitor monitor, MonitorRequest config) {
        long started = System.nanoTime();
        Instant certificateExpiry = null;
        java.util.concurrent.atomic.AtomicReference<Integer> observedStatus = new java.util.concurrent.atomic.AtomicReference<>();
        try {
            URI uri = appendQuery(destinations.validate(monitor.getUrl()), config.queryParameters());
            InetAddress[] addresses = destinations.resolve(uri.getHost());
            if (uri.getScheme().equalsIgnoreCase("https"))
                certificateExpiry = CertificateExpiryReader.read(uri, addresses, monitor.getTimeoutMillis());
            ClassicHttpRequest request = buildRequest(monitor, config, uri);
            RequestConfig requestConfig = RequestConfig.custom()
                    .setConnectionRequestTimeout(Timeout.ofMilliseconds(monitor.getTimeoutMillis()))
                    .setResponseTimeout(Timeout.ofMilliseconds(monitor.getTimeoutMillis())).build();
            ConnectionConfig connectionConfig = ConnectionConfig.custom()
                    .setConnectTimeout(Timeout.ofMilliseconds(monitor.getTimeoutMillis())).build();
            InMemoryDnsResolver pinnedDns = new InMemoryDnsResolver();
            pinnedDns.add(uri.getHost(), addresses);
            try (CloseableHttpClient client = HttpClients.custom()
                    .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
                            .setDnsResolver(pinnedDns).setDefaultConnectionConfig(connectionConfig).build())
                    .setDefaultRequestConfig(requestConfig).disableRedirectHandling().build()) {
                int status = client.execute(request, response -> {
                    observedStatus.set(response.getCode());
                    long bytes = 0;
                    if (response.getEntity() != null) {
                        try (InputStream input = response.getEntity().getContent()) {
                            byte[] buffer = new byte[8192]; int read;
                            while ((read = input.read(buffer)) != -1) {
                                bytes += read;
                                if (bytes > MAX_RESPONSE_BYTES) throw new ResponseTooLargeException();
                            }
                        }
                    }
                    return response.getCode();
                });
                long elapsed = elapsedMillis(started);
                String detail = status >= 300 && status < 400 ? "Redirect response blocked." : null;
                return new HttpCheckResult(status, status >= 200 && status < 300, elapsed, detail, certificateExpiry);
            }
        } catch (Exception exception) {
            String detail = exception instanceof ResponseTooLargeException ? "Response exceeded the 1 MiB limit."
                    : exception instanceof BadRequestException ? "Destination rejected by SSRF policy."
                    : isTimeout(exception)
                    ? "Request timed out." : "Connection failed.";
            return new HttpCheckResult(observedStatus.get(), false, elapsedMillis(started), detail, certificateExpiry);
        }
    }

    private static boolean isTimeout(Throwable exception) {
        for (Throwable current = exception; current != null; current = current.getCause()) {
            if (current instanceof java.net.http.HttpTimeoutException || current instanceof java.net.SocketTimeoutException
                    || current instanceof java.io.InterruptedIOException) return true;
        }
        return false;
    }

    ClassicHttpRequest buildRequest(ApiMonitor monitor, MonitorRequest config, URI uri) {
        ClassicRequestBuilder builder = ClassicRequestBuilder.create(monitor.getMethod()).setUri(uri);
        for (Map.Entry<String, String> header : safeHeaders(config.headers()).entrySet())
            builder.addHeader(header.getKey(), header.getValue());
        applyAuthentication(builder, config);
        if (config.jsonBody() != null && !config.jsonBody().isEmpty())
            builder.setEntity(new StringEntity(toJson(config.jsonBody()), ContentType.APPLICATION_JSON));
        return builder.build();
    }

    private static Map<String, String> safeHeaders(Map<String, String> headers) {
        if (headers == null) return Map.of();
        for (String key : headers.keySet()) {
            String normalized = key.toLowerCase(java.util.Locale.ROOT);
            if (normalized.equals("host") || normalized.equals("connection") || normalized.equals("content-length")
                    || normalized.equals("transfer-encoding") || normalized.equals("cookie")
                    || normalized.equals("authorization") || normalized.startsWith("proxy-"))
                throw new BadRequestException("This request header cannot be configured.");
            if (key.contains("\r") || key.contains("\n")) throw new BadRequestException("Invalid request header.");
        }
        return headers;
    }

    static void validateHeaders(Map<String, String> headers) { safeHeaders(headers); }

    private static void applyAuthentication(ClassicRequestBuilder builder, MonitorRequest config) {
        if (config.authType() == null || config.authType() == MonitorAuthType.NONE) return;
        if (config.authType() == MonitorAuthType.BEARER && config.authSecret() != null)
            builder.setHeader("Authorization", "Bearer " + config.authSecret());
        else if (config.authType() == MonitorAuthType.BASIC && config.authUsername() != null && config.authSecret() != null) {
            String encoded = Base64.getEncoder().encodeToString((config.authUsername() + ":" + config.authSecret())
                    .getBytes(StandardCharsets.UTF_8));
            builder.setHeader("Authorization", "Basic " + encoded);
        }
    }

    private static URI appendQuery(URI base, Map<String, String> parameters) {
        if (parameters == null || parameters.isEmpty()) return base;
        StringBuilder result = new StringBuilder(base.toASCIIString());
        result.append(base.getRawQuery() == null ? '?' : '&');
        boolean first = true;
        for (var entry : parameters.entrySet()) {
            if (!first) result.append('&'); first = false;
            result.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)).append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        return URI.create(result.toString());
    }

    private static String toJson(Map<String, Object> body) { return new tools.jackson.databind.json.JsonMapper().writeValueAsString(body); }

    private static long elapsedMillis(long started) { return Math.max(0, (System.nanoTime() - started) / 1_000_000); }
    private static final class ResponseTooLargeException extends RuntimeException { }
}

record HttpCheckResult(Integer status, boolean success, long durationMillis, String errorDetails, Instant sslExpiresAt) { }
