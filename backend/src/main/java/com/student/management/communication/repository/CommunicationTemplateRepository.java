package com.student.management.communication.repository;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.entity.CommunicationTemplate;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CommunicationTemplateRepository extends Repository<CommunicationTemplate, Long> {
    CommunicationTemplate save(CommunicationTemplate template);

    <S extends CommunicationTemplate> List<S> saveAll(Iterable<S> templates);

    @Query("""
            SELECT t
            FROM CommunicationTemplate t
            WHERE t.organizationId IS NULL
            """)
    List<CommunicationTemplate> findPlatformDefaults();

    @Query("""
            SELECT t
            FROM CommunicationTemplate t
            WHERE t.organizationId = :organizationId
            """)
    List<CommunicationTemplate> findOverrides(@Param("organizationId") Long organizationId);

    /**
     * Active candidates for one key/channel: the school's own template and/or the platform default.
     * Always bound to a concrete school; the caller prefers the school's own row.
     */
    @Query("""
            SELECT t
            FROM CommunicationTemplate t
            WHERE t.templateKey = :templateKey
              AND t.channel = :channel
              AND t.active = TRUE
              AND (t.organizationId = :organizationId OR t.organizationId IS NULL)
            """)
    List<CommunicationTemplate> findEffectiveCandidates(@Param("organizationId") Long organizationId,
                                                        @Param("templateKey") String templateKey,
                                                        @Param("channel") NotificationChannel channel);

    @Query("""
            SELECT t
            FROM CommunicationTemplate t
            WHERE t.organizationId = :organizationId
              AND t.templateKey = :templateKey
              AND t.channel = :channel
            """)
    Optional<CommunicationTemplate> findOverride(@Param("organizationId") Long organizationId,
                                                 @Param("templateKey") String templateKey,
                                                 @Param("channel") NotificationChannel channel);
}
