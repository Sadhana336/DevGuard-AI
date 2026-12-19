package com.devguard.api.monitor;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import com.devguard.api.auth.IdentityService;
import com.devguard.api.auth.RegistrationRequest;
import com.devguard.api.project.ProjectRequest;
import com.devguard.api.project.ProjectService;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.devguard.api.testutil.TestConfigSecrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest
@Transactional
class MonitorSchedulerIntegrationTest {
    @DynamicPropertySource
    static void testSecrets(DynamicPropertyRegistry registry) {
        registry.add("MONITOR_CONFIG_ENCRYPTION_KEY", TestConfigSecrets::monitorEncryptionKey);
    }

    @Autowired private IdentityService identities;
    @Autowired private ProjectService projects;
    @Autowired private MonitorService monitors;
    @Autowired private MonitorScheduler scheduler;
    @Autowired private ApiMonitorRepository monitorRepository;
    @MockitoBean private PublicDestinationResolver destinations;

    @Test
    void scheduledCheckUsesRealHttpResponsePersistsResultAndUpdatesStatistics() throws Exception {
        stubLocalResolver();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ExecutorService executor = Executors.newCachedThreadPool();
        AtomicReference<String> requestedPath = new AtomicReference<>();
        server.setExecutor(executor);
        server.createContext("/health", exchange -> {
            requestedPath.set(exchange.getRequestURI().getPath());
            byte[] response = "healthy".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) { output.write(response); }
        });
        server.start();
        try {
            var user = identities.register(new RegistrationRequest("Scheduler Owner", email(), "A-long-enough-test-password-123"));
            var project = projects.create(user.id(), new ProjectRequest("Scheduled Monitor Project", null));
            String url = "http://monitor.example:" + server.getAddress().getPort() + "/health";
            MonitorResponse monitor = monitors.create(project.id(), user.id(), new MonitorRequest("Health",
                    url, MonitorMethod.GET, 30, 5000, Map.of(), Map.of(), MonitorAuthType.NONE,
                    null, null, null, true));

            scheduler.runDueChecks();

            var history = monitors.history(project.id(), monitor.id(), user.id());
            assertThat(requestedPath.get()).isEqualTo("/health");
            assertThat(history).hasSize(1);
            assertThat(history.getFirst().httpStatus()).isEqualTo(200);
            assertThat(history.getFirst().successful()).isTrue();
            assertThat(history.getFirst().responseTimeMillis()).isGreaterThanOrEqualTo(0);
            assertThat(history.getFirst().checkedAt()).isNotNull();
            var stats = monitors.stats(project.id(), monitor.id(), user.id());
            assertThat(stats.checks()).isEqualTo(1);
            assertThat(stats.uptimePercent()).isEqualTo(100.0);
            assertThat(stats.averageLatencyMillis()).isGreaterThanOrEqualTo(0);
            assertThat(stats.p95LatencyMillis()).isGreaterThanOrEqualTo(0);
            assertThat(stats.latestCheckAt()).isEqualTo(history.getFirst().checkedAt());
            assertThat(monitorRepository.findById(monitor.id()).orElseThrow().getSslExpiresAt()).isNull();
        } finally {
            server.stop(0);
            executor.shutdownNow();
        }
    }

    @Test
    void scheduledHttpsCheckPersistsCertificateExpiryEvenWhenUntrustedCertificateFailsRequest() throws Exception {
        stubLocalResolver();
        try (ControlledTestCertificate certificate = ControlledTestCertificate.create()) {
            HttpsServer server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            ExecutorService executor = Executors.newCachedThreadPool();
            server.setHttpsConfigurator(new HttpsConfigurator(certificate.serverContext()));
            server.setExecutor(executor);
            server.createContext("/certificate", exchange -> { exchange.sendResponseHeaders(200, -1); exchange.close(); });
            server.start();
            try {
                var user = identities.register(new RegistrationRequest("TLS Owner", email(), "A-long-enough-test-password-123"));
                var project = projects.create(user.id(), new ProjectRequest("TLS Monitor Project", null));
                String url = "https://localhost:" + server.getAddress().getPort() + "/certificate";
                MonitorResponse monitor = monitors.create(project.id(), user.id(), new MonitorRequest("TLS",
                        url, MonitorMethod.GET, 30, 5000, Map.of(), Map.of(), MonitorAuthType.NONE,
                        null, null, null, true));

                scheduler.runDueChecks();

                ApiMonitor stored = monitorRepository.findById(monitor.id()).orElseThrow();
                assertThat(stored.getSslExpiresAt()).isEqualTo(CertificateExpiryReader.expiryOf(certificate.certificate()));
                var history = monitors.history(project.id(), monitor.id(), user.id());
                assertThat(history).hasSize(1);
                assertThat(history.getFirst().successful()).isFalse();
                assertThat(history.getFirst().errorDetails()).isEqualTo("Connection failed.");
            } finally {
                server.stop(0);
                executor.shutdownNow();
            }
        }
    }

    private void stubLocalResolver() throws Exception {
        when(destinations.validate(anyString())).thenAnswer(invocation -> URI.create(invocation.getArgument(0)));
        when(destinations.resolve(anyString())).thenReturn(new InetAddress[] {InetAddress.getByName("127.0.0.1")});
    }

    private String email() { return "scheduler-" + UUID.randomUUID() + "@example.test"; }
}
