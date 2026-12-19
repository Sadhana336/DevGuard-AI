package com.devguard.api.project;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import com.devguard.api.user.AppUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal AppUserPrincipal principal,
                                                   @Valid @RequestBody ProjectRequest request) {
        ProjectResponse project = projectService.create(principal.id(), request);
        return ResponseEntity.created(URI.create("/api/projects/" + project.id())).body(project);
    }

    @GetMapping
    public List<ProjectResponse> list(@AuthenticationPrincipal AppUserPrincipal principal) {
        return projectService.list(principal.id());
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@PathVariable UUID projectId,
                               @AuthenticationPrincipal AppUserPrincipal principal) {
        return projectService.get(projectId, principal.id());
    }

    @PutMapping("/{projectId}")
    public ProjectResponse update(@PathVariable UUID projectId,
                                  @AuthenticationPrincipal AppUserPrincipal principal,
                                  @Valid @RequestBody ProjectRequest request) {
        return projectService.update(projectId, principal.id(), request);
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> delete(@PathVariable UUID projectId,
                                       @AuthenticationPrincipal AppUserPrincipal principal) {
        projectService.delete(projectId, principal.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{projectId}/members")
    public List<ProjectMemberResponse> members(@PathVariable UUID projectId,
                                               @AuthenticationPrincipal AppUserPrincipal principal) {
        return projectService.listMembers(projectId, principal.id());
    }

    @PostMapping("/{projectId}/members")
    public ResponseEntity<ProjectMemberResponse> addMember(@PathVariable UUID projectId,
                                                            @AuthenticationPrincipal AppUserPrincipal principal,
                                                            @Valid @RequestBody AddProjectMemberRequest request) {
        ProjectMemberResponse member = projectService.addMember(projectId, principal.id(), request);
        return ResponseEntity.created(URI.create("/api/projects/" + projectId + "/members/" + member.userId()))
                .body(member);
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    public ResponseEntity<Void> removeMember(@PathVariable UUID projectId, @PathVariable UUID userId,
                                             @AuthenticationPrincipal AppUserPrincipal principal) {
        projectService.removeMember(projectId, principal.id(), userId);
        return ResponseEntity.noContent().build();
    }
}
