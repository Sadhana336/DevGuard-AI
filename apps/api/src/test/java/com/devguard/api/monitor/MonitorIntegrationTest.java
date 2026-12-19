package com.devguard.api.monitor;

import java.util.UUID;
import java.util.Map;

import com.devguard.api.project.ProjectRequest;
import com.devguard.api.project.ProjectResponse;
import com.devguard.api.project.ProjectService;
import com.devguard.api.project.ProjectRepository;
import com.devguard.api.project.ProjectMemberRepository;
import com.devguard.api.project.ProjectMember;
import com.devguard.api.project.ProjectRole;
import com.devguard.api.auth.IdentityService;
import com.devguard.api.auth.RegistrationRequest;
import com.devguard.api.user.AppUserRepository;
import com.devguard.api.common.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.devguard.api.testutil.TestConfigSecrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class MonitorIntegrationTest {
    @DynamicPropertySource
    static void testSecrets(DynamicPropertyRegistry registry) {
        registry.add("MONITOR_CONFIG_ENCRYPTION_KEY", TestConfigSecrets::monitorEncryptionKey);
    }

    @Autowired private IdentityService identities;
    @Autowired private ProjectService projects;
    @Autowired private AppUserRepository users;
    @Autowired private ProjectMemberRepository members;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private MonitorService monitors;
    @Autowired private ApiMonitorRepository monitorRepository;

    @Test
    void persistsEncryptedConfigurationAndEnforcesProjectMembershipRoles() {
        var owner = identities.register(new RegistrationRequest("Monitor Owner", email(), "A-long-enough-test-password-123"));
        ProjectResponse project = projects.create(owner.id(), new ProjectRequest("Monitor Project", null));
        var viewer = identities.register(new RegistrationRequest("Monitor Viewer", email(), "A-long-enough-test-password-123"));
        members.save(new ProjectMember(UUID.randomUUID(),
                projectRepository.findById(project.id()).orElseThrow(),
                users.findById(viewer.id()).orElseThrow(), ProjectRole.VIEWER, java.time.Instant.now()));
        String secret = "test-bearer-secret-" + UUID.randomUUID();
        MonitorRequest request = new MonitorRequest("Ping", "https://1.1.1.1/health", MonitorMethod.GET,
                60, 5000, Map.of("X-Private", "header-secret"), Map.of("token", secret),
                MonitorAuthType.BEARER, null, secret, null, false);

        MonitorResponse created = monitors.create(project.id(), owner.id(), request);

        assertThat(created.id()).isNotNull();
        assertThat(created.toString()).doesNotContain(secret).doesNotContain("header-secret");
        ApiMonitor stored = monitorRepository.findById(created.id()).orElseThrow();
        assertThat(stored.getEncryptedConfig()).doesNotContain(secret).doesNotContain("header-secret");
        assertThat(monitors.list(project.id(), viewer.id())).hasSize(1);
        assertThatThrownBy(() -> monitors.create(project.id(), viewer.id(), request))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> monitors.list(project.id(), UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);

        MonitorResponse patched = monitors.patch(project.id(), created.id(), owner.id(),
                new MonitorPatchRequest("Renamed", null, null, null, null, null, null, null, null, null, null, null));
        assertThat(patched.name()).isEqualTo("Renamed");
        assertThat(monitors.get(project.id(), created.id(), owner.id()).name()).isEqualTo("Renamed");
        monitors.delete(project.id(), created.id(), owner.id());
        assertThat(monitorRepository.findById(created.id())).isEmpty();
    }

    private String email() { return "monitor-" + UUID.randomUUID() + "@example.test"; }
}
