package com.devguard.api.monitor;

import java.time.Instant;
import java.util.UUID;

import com.devguard.api.project.Project;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "api_monitors")
public class ApiMonitor {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "project_id", nullable = false) private Project project;
    @Column(nullable = false, length = 120) private String name;
    @Column(name = "target_url", nullable = false, length = 2048) private String url;
    @Column(name = "http_method", nullable = false, length = 8) private String method;
    @Column(name = "interval_seconds", nullable = false) private int intervalSeconds;
    @Column(name = "timeout_millis", nullable = false) private int timeoutMillis;
    @Column(name = "encrypted_request_config", nullable = false, columnDefinition = "text") private String encryptedConfig;
    @Column(nullable = false) private boolean enabled;
    @Column(name = "ssl_expires_at") private Instant sslExpiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected ApiMonitor() { }
    public ApiMonitor(UUID id, Project project, String name, String url, String method, int intervalSeconds,
                      int timeoutMillis, String encryptedConfig, boolean enabled, Instant now) {
        this.id = id; this.project = project; this.name = name; this.url = url; this.method = method;
        this.intervalSeconds = intervalSeconds; this.timeoutMillis = timeoutMillis;
        this.encryptedConfig = encryptedConfig; this.enabled = enabled; this.createdAt = now; this.updatedAt = now;
    }
    public void update(String name, String url, String method, int intervalSeconds, int timeoutMillis,
                       String encryptedConfig, boolean enabled, Instant now) {
        this.name = name; this.url = url; this.method = method; this.intervalSeconds = intervalSeconds;
        this.timeoutMillis = timeoutMillis; this.encryptedConfig = encryptedConfig;
        this.enabled = enabled; this.updatedAt = now;
    }
    public void setSslExpiresAt(Instant value) { this.sslExpiresAt = value; }
    public UUID getId() { return id; }
    public Project getProject() { return project; }
    public String getName() { return name; }
    public String getUrl() { return url; }
    public String getMethod() { return method; }
    public int getIntervalSeconds() { return intervalSeconds; }
    public int getTimeoutMillis() { return timeoutMillis; }
    public String getEncryptedConfig() { return encryptedConfig; }
    public boolean isEnabled() { return enabled; }
    public Instant getSslExpiresAt() { return sslExpiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
