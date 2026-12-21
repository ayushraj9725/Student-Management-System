package com.student.management.communication.repository;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.enums.NotificationSourceType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeliveryLogRepository extends Repository<DeliveryLog, Long> {
    DeliveryLog save(DeliveryLog log);

    <S extends DeliveryLog> List<S> saveAll(Iterable<S> logs);

    /** System-wide retention sweep (spans schools by design). Only finished rows, never queued ones. */
    @Query("""
            SELECT d.id
            FROM DeliveryLog d
            WHERE d.createdAt < :before
              AND d.status <> :queued
            ORDER BY d.createdAt ASC
            """)
    List<Long> findFinishedIdsOlderThan(@Param("before") java.time.ZonedDateTime before,
                                        @Param("queued") DeliveryLog.Status queued, Pageable pageable);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM DeliveryLog d
            WHERE d.id IN :ids
            """)
    int deleteByIds(@Param("ids") List<Long> ids);

    @Query("""
            SELECT d
            FROM DeliveryLog d
            WHERE d.organizationId = :organizationId
              AND d.id IN :ids
              AND d.status IN :statuses
            ORDER BY d.id ASC
            """)
    List<DeliveryLog> findByIds(@Param("organizationId") Long organizationId, @Param("ids") Collection<Long> ids,
                                @Param("statuses") Collection<DeliveryLog.Status> statuses);

    @Query("""
            SELECT d.recipientUserId
            FROM DeliveryLog d
            WHERE d.organizationId = :organizationId
              AND d.sourceType = :sourceType
              AND d.sourceId = :sourceId
              AND d.channel = :channel
              AND d.recipientUserId IN :recipientIds
            """)
    List<Long> findExistingRecipientIds(@Param("organizationId") Long organizationId,
                                        @Param("sourceType") NotificationSourceType sourceType,
                                        @Param("sourceId") Long sourceId,
                                        @Param("channel") NotificationChannel channel,
                                        @Param("recipientIds") Collection<Long> recipientIds);

    @Query("""
            SELECT d.status, COUNT(d)
            FROM DeliveryLog d
            WHERE d.organizationId = :organizationId
              AND d.sourceType = :sourceType
              AND d.sourceId = :sourceId
              AND d.channel = :channel
            GROUP BY d.status
            """)
    List<Object[]> countByStatus(@Param("organizationId") Long organizationId,
                                 @Param("sourceType") NotificationSourceType sourceType,
                                 @Param("sourceId") Long sourceId,
                                 @Param("channel") NotificationChannel channel);

    @Query("""
            SELECT d
            FROM DeliveryLog d
            WHERE d.organizationId = :organizationId
              AND d.id = :id
            """)
    Optional<DeliveryLog> findDeliveryLog(@Param("id") Long id, @Param("organizationId") Long organizationId);

    @Query(value = """
            SELECT d
            FROM DeliveryLog d
            WHERE d.organizationId = :organizationId
              AND (:channel IS NULL OR d.channel = :channel)
              AND (:status IS NULL OR d.status = :status)
              AND (:sourceType IS NULL OR d.sourceType = :sourceType)
              AND (:sourceId IS NULL OR d.sourceId = :sourceId)
            ORDER BY d.createdAt DESC, d.id DESC
            """, countQuery = """
            SELECT COUNT(d)
            FROM DeliveryLog d
            WHERE d.organizationId = :organizationId
              AND (:channel IS NULL OR d.channel = :channel)
              AND (:status IS NULL OR d.status = :status)
              AND (:sourceType IS NULL OR d.sourceType = :sourceType)
              AND (:sourceId IS NULL OR d.sourceId = :sourceId)
            """)
    Page<DeliveryLog> searchDeliveryLogs(@Param("organizationId") Long organizationId,
                                         @Param("channel") NotificationChannel channel,
                                         @Param("status") DeliveryLog.Status status,
                                         @Param("sourceType") NotificationSourceType sourceType,
                                         @Param("sourceId") Long sourceId, Pageable pageable);

    @Query(value = """
            SELECT d
            FROM DeliveryLog d
            WHERE d.organizationId = :organizationId
            ORDER BY d.createdAt DESC, d.id DESC
            """, countQuery = """
            SELECT COUNT(d)
            FROM DeliveryLog d
            WHERE d.organizationId = :organizationId
            """)
    Page<DeliveryLog> findDeliveryLogs(@Param("organizationId") Long organizationId, Pageable pageable);
}
