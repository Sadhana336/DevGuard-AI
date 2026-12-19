package com.devguard.api.project;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {

    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    List<ProjectMember> findAllByProjectIdOrderByCreatedAtAsc(UUID projectId);

    @Query("select member.project from ProjectMember member where member.user.id = :userId order by member.project.createdAt desc")
    List<Project> findProjectsForUser(@Param("userId") UUID userId);
}
