package com.devguard.api.project;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.devguard.api.common.ConflictException;
import com.devguard.api.common.ResourceNotFoundException;
import com.devguard.api.user.AppUser;
import com.devguard.api.user.AppUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final AppUserRepository users;

    public ProjectService(ProjectRepository projects, ProjectMemberRepository members, AppUserRepository users) {
        this.projects = projects;
        this.members = members;
        this.users = users;
    }

    @Transactional
    public ProjectResponse create(UUID ownerId, ProjectRequest request) {
        AppUser owner = users.findById(ownerId).orElseThrow(() -> new ResourceNotFoundException("User not found."));
        Instant now = Instant.now();
        Project project = projects.save(new Project(UUID.randomUUID(), owner, request.name().trim(),
                normalizeDescription(request.description()), now));
        members.save(new ProjectMember(UUID.randomUUID(), project, owner, ProjectRole.OWNER, now));
        return ProjectResponse.from(project);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> list(UUID userId) {
        return members.findProjectsForUser(userId).stream().map(ProjectResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(UUID projectId, UUID userId) {
        requireMember(projectId, userId);
        return ProjectResponse.from(findProject(projectId));
    }

    @Transactional
    public ProjectResponse update(UUID projectId, UUID userId, ProjectRequest request) {
        ProjectMember membership = requireMember(projectId, userId);
        if (membership.getRole() == ProjectRole.VIEWER) {
            throw new AccessDeniedException("Project viewer cannot update project.");
        }
        Project project = findProject(projectId);
        project.update(request.name().trim(), normalizeDescription(request.description()), Instant.now());
        return ProjectResponse.from(project);
    }

    @Transactional
    public void delete(UUID projectId, UUID userId) {
        ProjectMember membership = requireMember(projectId, userId);
        if (membership.getRole() != ProjectRole.OWNER) {
            throw new AccessDeniedException("Only the project owner can delete the project.");
        }
        projects.delete(membership.getProject());
    }

    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> listMembers(UUID projectId, UUID userId) {
        requireMember(projectId, userId);
        return members.findAllByProjectIdOrderByCreatedAtAsc(projectId)
                .stream().map(ProjectMemberResponse::from).toList();
    }

    @Transactional
    public ProjectMemberResponse addMember(UUID projectId, UUID actorId, AddProjectMemberRequest request) {
        Project project = requireOwner(projectId, actorId);
        String email = normalizeEmail(request.email());
        AppUser user = users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (request.role() == ProjectRole.OWNER) {
            throw new ConflictException("A project can only have one owner.");
        }
        if (members.existsByProjectIdAndUserId(projectId, user.getId())) {
            throw new ConflictException("The user is already a project member.");
        }
        ProjectMember member = new ProjectMember(UUID.randomUUID(), project, user, request.role(), Instant.now());
        try {
            return ProjectMemberResponse.from(members.saveAndFlush(member));
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("The user is already a project member.");
        }
    }

    @Transactional
    public void removeMember(UUID projectId, UUID actorId, UUID memberUserId) {
        requireOwner(projectId, actorId);
        ProjectMember membership = members.findByProjectIdAndUserId(projectId, memberUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found."));
        if (membership.getRole() == ProjectRole.OWNER) {
            throw new ConflictException("The project owner cannot be removed.");
        }
        members.delete(membership);
    }

    private ProjectMember requireMember(UUID projectId, UUID userId) {
        return members.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found."));
    }

    private Project requireOwner(UUID projectId, UUID userId) {
        Project project = findProject(projectId);
        if (!project.getOwner().getId().equals(userId)) {
            throw new ResourceNotFoundException("Project not found.");
        }
        return project;
    }

    private Project findProject(UUID projectId) {
        return projects.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found."));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }
}
