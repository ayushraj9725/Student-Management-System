package com.student.management.communication.repository;

import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.dto.response.UnreadCountResponse;
import com.student.management.communication.entity.UserNotification;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.repository.projection.InboxItemView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserNotificationRepository extends Repository<UserNotification, Long> {
    UserNotification save(UserNotification notification);

    @Query("""
            SELECT n
            FROM UserNotification n
            WHERE n.organizationId = :organizationId
              AND n.recipientUserId = :recipientUserId
              AND n.id = :id
            """)
    Optional<UserNotification> findInboxItem(@Param("id") Long id,
                                             @Param("organizationId") Long organizationId,
                                             @Param("recipientUserId") Long recipientUserId);

    @Query(value = """
            SELECT n.id AS id, n.sourceType AS sourceType, n.sourceId AS sourceId,
                   n.eventCode AS eventCode, n.title AS title, n.message AS message,
                   n.category AS category, n.priority AS priority, n.actionUrl AS actionUrl,
                   n.read AS read, n.readAt AS readAt, n.createdAt AS createdAt
            FROM UserNotification n
            WHERE n.organizationId = :organizationId
              AND n.recipientUserId = :recipientUserId
              AND (:unreadOnly = FALSE OR n.read = FALSE)
              AND (:category IS NULL OR n.category = :category)
            """, countQuery = """
            SELECT COUNT(n)
            FROM UserNotification n
            WHERE n.organizationId = :organizationId
              AND n.recipientUserId = :recipientUserId
              AND (:unreadOnly = FALSE OR n.read = FALSE)
              AND (:category IS NULL OR n.category = :category)
            """)
    Page<InboxItemView> findInbox(@Param("organizationId") Long organizationId,
                                  @Param("recipientUserId") Long recipientUserId,
                                  @Param("unreadOnly") boolean unreadOnly,
                                  @Param("category") NotificationCategory category,
                                  Pageable pageable);

    @Query("""
            SELECT NEW com.student.management.communication.dto.response.UnreadCountResponse(
                COUNT(n), MAX(n.id)
            )
            FROM UserNotification n
            WHERE n.organizationId = :organizationId
              AND n.recipientUserId = :recipientUserId
              AND n.read = FALSE
            """)
    UnreadCountResponse countUnread(@Param("organizationId") Long organizationId,
                                    @Param("recipientUserId") Long recipientUserId);

    @Query("""
            SELECT n.recipientUserId
            FROM UserNotification n
            WHERE n.organizationId = :organizationId
              AND n.sourceType = :sourceType
              AND n.sourceId = :sourceId
              AND n.recipientUserId IN :recipientIds
            """)
    List<Long> findExistingRecipientIds(@Param("organizationId") Long organizationId,
                                        @Param("sourceType") NotificationSourceType sourceType,
                                        @Param("sourceId") Long sourceId,
                                        @Param("recipientIds") Collection<Long> recipientIds);

    @Query("""
            SELECT COUNT(n)
            FROM UserNotification n
            WHERE n.organizationId = :organizationId
              AND n.sourceType = :sourceType
              AND n.sourceId = :sourceId
            """)
    long countBySource(@Param("organizationId") Long organizationId,
                       @Param("sourceType") NotificationSourceType sourceType,
                       @Param("sourceId") Long sourceId);

    /** System-wide retention sweep (spans schools by design). */
    @Query("""
            SELECT n.id
            FROM UserNotification n
            WHERE n.read = TRUE
              AND n.createdAt < :before
            ORDER BY n.createdAt ASC
            """)
    List<Long> findReadIdsOlderThan(@Param("before") ZonedDateTime before, Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM UserNotification n
            WHERE n.id IN :ids
            """)
    int deleteByIds(@Param("ids") List<Long> ids);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE UserNotification n
            SET n.read = TRUE, n.readAt = :now, n.updatedAt = :now, n.updatedBy = :recipientUserId
            WHERE n.organizationId = :organizationId
              AND n.recipientUserId = :recipientUserId
              AND n.id = :id
              AND n.read = FALSE
            """)
    int markRead(@Param("id") Long id, @Param("organizationId") Long organizationId,
                 @Param("recipientUserId") Long recipientUserId, @Param("now") ZonedDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE UserNotification n
            SET n.read = TRUE, n.readAt = :now, n.updatedAt = :now, n.updatedBy = :recipientUserId
            WHERE n.organizationId = :organizationId
              AND n.recipientUserId = :recipientUserId
              AND n.read = FALSE
            """)
    int markAllRead(@Param("organizationId") Long organizationId,
                    @Param("recipientUserId") Long recipientUserId, @Param("now") ZonedDateTime now);
}
