package com.devguard.api.project;

import java.time.Instant;
import java.util.UUID;

public record ProjectMemberResponse(UUID id, UUID userId, String name, String email,
                                    ProjectRole role, Instant createdAt) {

    public static ProjectMemberResponse from(ProjectMember member) {
        return new ProjectMemberResponse(member.getId(), member.getUser().getId(), member.getUser().getName(),
                member.getUser().getEmail(), member.getRole(), member.getCreatedAt());
    }
}
