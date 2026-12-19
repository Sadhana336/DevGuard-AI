package com.devguard.api.monitor;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.time.Duration;
import java.time.temporal.ChronoUnit;

import com.devguard.api.common.ResourceNotFoundException;
import com.devguard.api.project.Project;
import com.devguard.api.project.ProjectMember;
import com.devguard.api.project.ProjectMemberRepository;
import com.devguard.api.project.ProjectRepository;
import com.devguard.api.project.ProjectRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MonitorService {
    private final ApiMonitorRepository monitors;
    private final MonitorCheckRepository checks;
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final MonitorConfigCipher cipher;
    private final PublicDestinationResolver destinations;
    private final MonitorHttpClient http;
    private final AnalyticsClient analytics;

    public MonitorService(ApiMonitorRepository monitors, MonitorCheckRepository checks, ProjectRepository projects,
                          ProjectMemberRepository members, MonitorConfigCipher cipher,
                          PublicDestinationResolver destinations, MonitorHttpClient http, AnalyticsClient analytics) {
        this.monitors = monitors; this.checks = checks; this.projects = projects; this.members = members;
        this.cipher = cipher; this.destinations = destinations; this.http = http; this.analytics = analytics;
    }

    @Transactional
    public MonitorResponse create(UUID projectId, UUID actorId, MonitorRequest request) {
        requireEditor(projectId, actorId);
        Project project = projects.findById(projectId).orElseThrow(() -> new ResourceNotFoundException("Project not found."));
        validate(request);
        Instant now = Instant.now();
        ApiMonitor monitor = new ApiMonitor(UUID.randomUUID(), project, request.name().trim(),
                destinations.validate(request.url()).toASCIIString(), request.method().name(), request.intervalSeconds(),
                request.timeoutMillis(), cipher.encrypt(request), request.enabled() == null || request.enabled(), now);
        return MonitorResponse.from(monitors.save(monitor));
    }

    @Transactional(readOnly = true)
    public List<MonitorResponse> list(UUID projectId, UUID actorId) {
        requireMember(projectId, actorId);
        return monitors.findAllByProjectIdOrderByCreatedAtDesc(projectId).stream().map(MonitorResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public MonitorResponse get(UUID projectId, UUID monitorId, UUID actorId) {
        requireMember(projectId, actorId);
        return MonitorResponse.from(findMonitor(projectId, monitorId));
    }

    @Transactional
    public MonitorResponse replace(UUID projectId, UUID monitorId, UUID actorId, MonitorRequest request) {
        requireEditor(projectId, actorId);
        validate(request);
        ApiMonitor monitor = findMonitor(projectId, monitorId);
        monitor.update(request.name().trim(), destinations.validate(request.url()).toASCIIString(), request.method().name(),
                request.intervalSeconds(), request.timeoutMillis(), cipher.encrypt(request),
                request.enabled() == null || request.enabled(), Instant.now());
        return MonitorResponse.from(monitor);
    }

    @Transactional
    public MonitorResponse patch(UUID projectId, UUID monitorId, UUID actorId, MonitorPatchRequest patch) {
        requireEditor(projectId, actorId);
        ApiMonitor current = findMonitor(projectId, monitorId);
        MonitorRequest old = cipher.decrypt(current.getEncryptedConfig());
        MonitorRequest merged = new MonitorRequest(
                patch.name() == null ? current.getName() : patch.name(),
                patch.url() == null ? current.getUrl() : patch.url(),
                patch.method() == null ? MonitorMethod.valueOf(current.getMethod()) : patch.method(),
                patch.intervalSeconds() == null ? current.getIntervalSeconds() : patch.intervalSeconds(),
                patch.timeoutMillis() == null ? current.getTimeoutMillis() : patch.timeoutMillis(),
                patch.headers() == null ? old.headers() : patch.headers(),
                patch.queryParameters() == null ? old.queryParameters() : patch.queryParameters(),
                patch.authType() == null ? old.authType() : patch.authType(),
                patch.authType() == MonitorAuthType.NONE ? null
                        : patch.authUsername() == null ? old.authUsername() : patch.authUsername(),
                patch.authType() == MonitorAuthType.NONE ? null
                        : patch.authSecret() == null ? old.authSecret() : patch.authSecret(),
                patch.jsonBody() == null ? old.jsonBody() : patch.jsonBody(),
                patch.enabled() == null ? current.isEnabled() : patch.enabled());
        validate(merged);
        current.update(merged.name().trim(), destinations.validate(merged.url()).toASCIIString(), merged.method().name(),
                merged.intervalSeconds(), merged.timeoutMillis(), cipher.encrypt(merged), merged.enabled(), Instant.now());
        return MonitorResponse.from(current);
    }

    @Transactional
    public void delete(UUID projectId, UUID monitorId, UUID actorId) {
        requireEditor(projectId, actorId);
        monitors.delete(findMonitor(projectId, monitorId));
    }

    @Transactional(readOnly = true)
    public List<MonitorCheckResponse> history(UUID projectId, UUID monitorId, UUID actorId) {
        requireMember(projectId, actorId);
        findMonitor(projectId, monitorId);
        return checks.findTop100ByMonitorIdOrderByCheckedAtDesc(monitorId).stream().map(MonitorCheckResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public MonitorStatsResponse stats(UUID projectId, UUID monitorId, UUID actorId) {
        requireMember(projectId, actorId);
        findMonitor(projectId, monitorId);
        List<MonitorCheck> recent = checks.findTop100ByMonitorIdOrderByCheckedAtDesc(monitorId);
        long successes = recent.stream().filter(MonitorCheck::isSuccessful).count();
        double average = recent.stream().mapToLong(MonitorCheck::getResponseTimeMillis).average().orElse(0);
        List<Long> sorted = recent.stream().map(MonitorCheck::getResponseTimeMillis).sorted().toList();
        long p95 = sorted.isEmpty() ? 0 : sorted.get((int) Math.ceil(sorted.size() * 0.95) - 1);
        return new MonitorStatsResponse(monitorId, recent.size(), recent.isEmpty() ? 0 : successes * 100.0 / recent.size(),
                average, p95, recent.stream().map(MonitorCheck::getCheckedAt).max(Comparator.naturalOrder()).orElse(null));
    }

    public AnalyticsResponse analytics(UUID projectId, UUID monitorId, UUID actorId, Instant from, Instant to) {
        requireMember(projectId, actorId);
        findMonitor(projectId, monitorId);
        Instant end = to == null ? Instant.now() : to;
        Instant start = from == null ? end.minus(24, ChronoUnit.HOURS) : from;
        if (!start.isBefore(end) || Duration.between(start, end).compareTo(Duration.ofDays(90)) > 0)
            throw new com.devguard.api.common.BadRequestException("Analytics range must be positive and no longer than 90 days.");
        List<AnalyticsCheck> history = checks
                .findAllByMonitorIdAndCheckedAtGreaterThanEqualAndCheckedAtLessThanOrderByCheckedAtAsc(monitorId, start, end)
                .stream().map(check -> new AnalyticsCheck(check.getCheckedAt(), check.getHttpStatus(),
                        check.isSuccessful(), check.getResponseTimeMillis())).toList();
        return analytics.analyze(monitorId, start, end, history);
    }

    @Transactional
    public MonitorCheckResponse runNow(UUID projectId, UUID monitorId, UUID actorId) {
        requireEditor(projectId, actorId);
        findMonitor(projectId, monitorId);
        return MonitorCheckResponse.from(execute(monitorId));
    }

    @Transactional
    public MonitorCheck execute(UUID monitorId) {
        ApiMonitor monitor = monitors.findById(monitorId)
                .orElseThrow(() -> new ResourceNotFoundException("Monitor not found."));
        MonitorRequest config = cipher.decrypt(monitor.getEncryptedConfig());
        HttpCheckResult result = http.execute(monitor, config);
        Instant now = Instant.now();
        monitor.setSslExpiresAt(result.sslExpiresAt());
        MonitorCheck check = new MonitorCheck(UUID.randomUUID(), monitor, result.status(), result.success(),
                result.durationMillis(), result.errorDetails(), now);
        return checks.save(check);
    }

    private void validate(MonitorRequest request) {
        if (request.authType() == MonitorAuthType.BASIC
                && (request.authUsername() == null || request.authSecret() == null))
            throw new com.devguard.api.common.BadRequestException("Basic authentication requires a username and password.");
        if (request.authType() == MonitorAuthType.BEARER && (request.authSecret() == null || request.authSecret().isBlank()))
            throw new com.devguard.api.common.BadRequestException("Bearer authentication requires a token.");
        if (request.headers() != null && request.headers().entrySet().stream()
                .anyMatch(entry -> entry.getKey().contains("\r") || entry.getKey().contains("\n")
                        || entry.getValue() == null || entry.getValue().contains("\r") || entry.getValue().contains("\n")))
            throw new com.devguard.api.common.BadRequestException("Invalid monitor request header.");
        MonitorHttpClient.validateHeaders(request.headers());
        if (request.queryParameters() != null && request.queryParameters().entrySet().stream()
                .anyMatch(entry -> entry.getKey() == null || entry.getValue() == null
                        || entry.getKey().contains("\r") || entry.getKey().contains("\n")))
            throw new com.devguard.api.common.BadRequestException("Invalid monitor query parameter.");
        destinations.validate(request.url());
    }

    private ApiMonitor findMonitor(UUID projectId, UUID monitorId) {
        return monitors.findByIdAndProjectId(monitorId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Monitor not found."));
    }

    private ProjectMember requireMember(UUID projectId, UUID actorId) {
        return members.findByProjectIdAndUserId(projectId, actorId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found."));
    }

    private void requireEditor(UUID projectId, UUID actorId) {
        ProjectMember member = requireMember(projectId, actorId);
        if (member.getRole() == ProjectRole.VIEWER)
            throw new AccessDeniedException("Only project owners and editors can manage monitors.");
    }
}
