package com.student.management.communication.repository;

import com.student.management.communication.entity.CommunicationSettings;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CommunicationSettingsRepository extends Repository<CommunicationSettings, Long> {
    CommunicationSettings save(CommunicationSettings settings);

    @Query("""
            SELECT s
            FROM CommunicationSettings s
            WHERE s.organizationId = :organizationId
            """)
    Optional<CommunicationSettings> findSettings(@Param("organizationId") Long organizationId);
}
