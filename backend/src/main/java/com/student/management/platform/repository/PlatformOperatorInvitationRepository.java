package com.student.management.platform.repository;

import com.student.management.platform.entity.PlatformOperatorInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlatformOperatorInvitationRepository extends JpaRepository<PlatformOperatorInvitation, Long> {

    Optional<PlatformOperatorInvitation> findByTokenHash(String tokenHash);

    Optional<PlatformOperatorInvitation> findByEmailIgnoreCase(String email);

    List<PlatformOperatorInvitation> findByStatus(String status);

    List<PlatformOperatorInvitation> findAllByOrderByCreatedAtDesc();
}
