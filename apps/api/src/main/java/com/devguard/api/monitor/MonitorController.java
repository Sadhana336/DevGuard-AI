package com.devguard.api.monitor;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.time.Instant;

import com.devguard.api.user.AppUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/monitors")
public class MonitorController {
    private final MonitorService service;
    public MonitorController(MonitorService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<MonitorResponse> create(@PathVariable UUID projectId,
            @AuthenticationPrincipal AppUserPrincipal user, @Valid @RequestBody MonitorRequest request) {
        MonitorResponse monitor = service.create(projectId, user.id(), request);
        return ResponseEntity.created(URI.create("/api/projects/" + projectId + "/monitors/" + monitor.id())).body(monitor);
    }
    @GetMapping public List<MonitorResponse> list(@PathVariable UUID projectId, @AuthenticationPrincipal AppUserPrincipal user) {
        return service.list(projectId, user.id());
    }
    @GetMapping("/{monitorId}") public MonitorResponse get(@PathVariable UUID projectId, @PathVariable UUID monitorId,
            @AuthenticationPrincipal AppUserPrincipal user) { return service.get(projectId, monitorId, user.id()); }
    @PutMapping("/{monitorId}") public MonitorResponse replace(@PathVariable UUID projectId, @PathVariable UUID monitorId,
            @AuthenticationPrincipal AppUserPrincipal user, @Valid @RequestBody MonitorRequest request) {
        return service.replace(projectId, monitorId, user.id(), request);
    }
    @PatchMapping("/{monitorId}") public MonitorResponse patch(@PathVariable UUID projectId, @PathVariable UUID monitorId,
            @AuthenticationPrincipal AppUserPrincipal user, @Valid @RequestBody MonitorPatchRequest request) {
        return service.patch(projectId, monitorId, user.id(), request);
    }
    @DeleteMapping("/{monitorId}") public ResponseEntity<Void> delete(@PathVariable UUID projectId, @PathVariable UUID monitorId,
            @AuthenticationPrincipal AppUserPrincipal user) {
        service.delete(projectId, monitorId, user.id()); return ResponseEntity.noContent().build();
    }
    @PostMapping("/{monitorId}/checks") public MonitorCheckResponse runNow(@PathVariable UUID projectId,
            @PathVariable UUID monitorId, @AuthenticationPrincipal AppUserPrincipal user) {
        return service.runNow(projectId, monitorId, user.id());
    }
    @GetMapping("/{monitorId}/checks") public List<MonitorCheckResponse> history(@PathVariable UUID projectId,
            @PathVariable UUID monitorId, @AuthenticationPrincipal AppUserPrincipal user) {
        return service.history(projectId, monitorId, user.id());
    }
    @GetMapping("/{monitorId}/stats") public MonitorStatsResponse stats(@PathVariable UUID projectId,
            @PathVariable UUID monitorId, @AuthenticationPrincipal AppUserPrincipal user) {
        return service.stats(projectId, monitorId, user.id());
    }
    @GetMapping("/{monitorId}/analytics") public AnalyticsResponse analytics(@PathVariable UUID projectId,
            @PathVariable UUID monitorId, @AuthenticationPrincipal AppUserPrincipal user,
            @org.springframework.web.bind.annotation.RequestParam(required = false) Instant from,
            @org.springframework.web.bind.annotation.RequestParam(required = false) Instant to) {
        return service.analytics(projectId, monitorId, user.id(), from, to);
    }
}
