package com.devguard.api.monitor;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.SSLContext;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MonitorHttpClientTest {
    @Test
    void executesRealGetAndPostRequestsAgainstControlledServer() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ExecutorService serverExecutor = Executors.newCachedThreadPool();
        server.setExecutor(serverExecutor);
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> header = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<Boolean> redirected = new AtomicReference<>(false);
        server.createContext("/probe", exchange -> {
            try { Thread.sleep(75); } catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
            method.set(exchange.getRequestMethod());
            header.set(exchange.getRequestHeaders().getFirst("X-Monitor-Test"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "controlled response".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) { output.write(response); }
        });
        server.createContext("/redirect", exchange -> {
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1/private");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.createContext("/private", exchange -> {
            redirected.set(true);
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        PublicDestinationResolver resolver = testResolver();
        MonitorHttpClient client = new MonitorHttpClient(resolver);
        try {
            String url = "http://probe.example:" + server.getAddress().getPort() + "/probe";
            for (MonitorMethod httpMethod : new MonitorMethod[] {MonitorMethod.GET, MonitorMethod.POST}) {
                whenDestination(resolver, url);
                ApiMonitor monitor = monitor(url, httpMethod.name(), 3000);
                MonitorRequest config = new MonitorRequest("probe", url, httpMethod, 30, 3000,
                        Map.of("X-Monitor-Test", "present"), Map.of(), MonitorAuthType.NONE,
                        null, null, httpMethod == MonitorMethod.POST ? Map.of("payload", "hello") : null, true);

                HttpCheckResult result = client.execute(monitor, config);

                assertThat(result.status()).isEqualTo(200);
                assertThat(result.success()).isTrue();
                assertThat(result.durationMillis()).isBetween(50L, 3000L);
                assertThat(result.errorDetails()).isNull();
                assertThat(method.get()).isEqualTo(httpMethod.name());
                assertThat(header.get()).isEqualTo("present");
                if (httpMethod == MonitorMethod.POST) assertThat(body.get()).contains("\"payload\":\"hello\"");
                else assertThat(body.get()).isEmpty();
            }

            String redirectUrl = "http://probe.example:" + server.getAddress().getPort() + "/redirect";
            whenDestination(resolver, redirectUrl);
            HttpCheckResult redirect = client.execute(monitor(redirectUrl, "GET", 3000),
                    request(redirectUrl, MonitorMethod.GET, 3000));
            assertThat(redirect.status()).isEqualTo(302);
            assertThat(redirect.success()).isFalse();
            assertThat(redirect.errorDetails()).isEqualTo("Redirect response blocked.");
            assertThat(redirected).hasValue(false);
        } finally {
            client.shutdown();
            server.stop(0);
            serverExecutor.shutdownNow();
        }
    }

    @Test
    void extractsExpiryFromControlledHttpsCertificateWithoutTrustingItForRequests() throws Exception {
        try (ControlledTestCertificate certificate = ControlledTestCertificate.create()) {
            HttpsServer server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            ExecutorService serverExecutor = Executors.newCachedThreadPool();
            server.setHttpsConfigurator(new HttpsConfigurator(certificate.serverContext()));
            server.setExecutor(serverExecutor);
            server.createContext("/certificate", exchange -> {
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            server.start();
            PublicDestinationResolver resolver = testResolver();
            MonitorHttpClient client = new MonitorHttpClient(resolver);
            try {
                String url = "https://localhost:" + server.getAddress().getPort() + "/certificate";
                whenDestination(resolver, url);
                HttpCheckResult result = client.execute(monitor(url, "GET", 3000), request(url, MonitorMethod.GET, 3000));

                assertThat(result.sslExpiresAt()).isEqualTo(CertificateExpiryReader.expiryOf(certificate.certificate()));
                assertThat(result.success()).isFalse(); // self-signed fixture is rejected by the real HTTP client.
                assertThat(result.errorDetails()).isEqualTo("Connection failed.");
            } finally {
                client.shutdown();
                server.stop(0);
                serverExecutor.shutdownNow();
            }
        }
    }

    @Test
    void recordsRequestTimeoutAndConnectionFailure() throws Exception {
        HttpServer slowServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ExecutorService serverExecutor = Executors.newCachedThreadPool();
        slowServer.setExecutor(serverExecutor);
        slowServer.createContext("/slow", exchange -> {
            try { Thread.sleep(2500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            try { exchange.sendResponseHeaders(200, -1); exchange.close(); } catch (Exception ignored) { }
        });
        slowServer.start();
        PublicDestinationResolver resolver = testResolver();
        MonitorHttpClient client = new MonitorHttpClient(resolver);
        try {
            String slowUrl = "http://probe.example:" + slowServer.getAddress().getPort() + "/slow";
            whenDestination(resolver, slowUrl);
            long started = System.nanoTime();
            HttpCheckResult timeout = client.execute(monitor(slowUrl, "GET", 1000), request(slowUrl, MonitorMethod.GET, 1000));
            long wallMillis = (System.nanoTime() - started) / 1_000_000;
            assertThat(timeout.success()).isFalse();
            assertThat(timeout.errorDetails()).isEqualTo("Request timed out.");
            assertThat(timeout.durationMillis()).isLessThan(2000);
            assertThat(wallMillis).isLessThan(2000);

            String refusedUrl = "http://probe.example:1/refused";
            whenDestination(resolver, refusedUrl);
            HttpCheckResult failure = client.execute(monitor(refusedUrl, "GET", 1000), request(refusedUrl, MonitorMethod.GET, 1000));
            assertThat(failure.success()).isFalse();
            assertThat(failure.status()).isNull();
            assertThat(failure.errorDetails()).isEqualTo("Connection failed.");
        } finally {
            client.shutdown();
            slowServer.stop(0);
            serverExecutor.shutdownNow();
        }
    }

    private static PublicDestinationResolver testResolver() throws Exception {
        // Test-only resolver: map the fixture's hostname to loopback. Production always uses the real public-address policy.
        PublicDestinationResolver resolver = mock(PublicDestinationResolver.class);
        when(resolver.resolve(anyString())).thenReturn(new InetAddress[] {InetAddress.getByName("127.0.0.1")});
        return resolver;
    }

    private static void whenDestination(PublicDestinationResolver resolver, String url) throws Exception {
        when(resolver.validate(url)).thenReturn(URI.create(url));
    }

    private static ApiMonitor monitor(String url, String method, int timeout) {
        ApiMonitor monitor = mock(ApiMonitor.class);
        when(monitor.getUrl()).thenReturn(url);
        when(monitor.getMethod()).thenReturn(method);
        when(monitor.getTimeoutMillis()).thenReturn(timeout);
        return monitor;
    }

    private static MonitorRequest request(String url, MonitorMethod method, int timeout) {
        return new MonitorRequest("probe", url, method, 30, timeout, Map.of(), Map.of(),
                MonitorAuthType.NONE, null, null, null, true);
    }
}
