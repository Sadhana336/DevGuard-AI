package com.devguard.api.project;

import java.time.Instant;
import java.util.UUID;

import com.devguard.api.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "project_members", uniqueConstraints =
        @UniqueConstraint(name = "uq_project_members_project_user", columnNames = {"project_id", "user_id"}))
public class ProjectMember {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProjectRole role;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ProjectMember() {
    }

    public ProjectMember(UUID id, Project project, AppUser user, ProjectRole role, Instant createdAt) {
        this.id = id;
        this.project = project;
        this.user = user;
        this.role = role;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public Project getProject() { return project; }
    public AppUser getUser() { return user; }
    public ProjectRole getRole() { return role; }
    public Instant getCreatedAt() { return createdAt; }
}
