package com.devguard.api.monitor;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "monitor_checks")
public class MonitorCheck {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "monitor_id", nullable = false) private ApiMonitor monitor;
    @Column(name = "http_status") private Integer httpStatus;
    @Column(nullable = false) private boolean successful;
    @Column(name = "response_time_millis", nullable = false) private long responseTimeMillis;
    @Column(name = "error_details", length = 500) private String errorDetails;
    @Column(name = "checked_at", nullable = false) private Instant checkedAt;
    protected MonitorCheck() { }
    public MonitorCheck(UUID id, ApiMonitor monitor, Integer httpStatus, boolean successful,
                        long responseTimeMillis, String errorDetails, Instant checkedAt) {
        this.id = id; this.monitor = monitor; this.httpStatus = httpStatus; this.successful = successful;
        this.responseTimeMillis = responseTimeMillis; this.errorDetails = errorDetails; this.checkedAt = checkedAt;
    }
    public UUID getId() { return id; }
    public Integer getHttpStatus() { return httpStatus; }
    public boolean isSuccessful() { return successful; }
    public long getResponseTimeMillis() { return responseTimeMillis; }
    public String getErrorDetails() { return errorDetails; }
    public Instant getCheckedAt() { return checkedAt; }
}
