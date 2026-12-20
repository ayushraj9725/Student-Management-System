package com.student.management.communication.repository;

import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.entity.Announcement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.ZonedDateTime;
import java.util.Optional;

public interface AnnouncementRepository extends Repository<Announcement, Long> {
    Announcement save(Announcement announcement);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Announcement a
            SET a.status = :status, a.totalRecipients = :totalRecipients, a.updatedAt = :now
            WHERE a.organizationId = :organizationId
              AND a.id = :id
            """)
    int updateProgress(@Param("id") Long id, @Param("organizationId") Long organizationId,
                       @Param("status") Announcement.Status status,
                       @Param("totalRecipients") int totalRecipients, @Param("now") ZonedDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Announcement a
            SET a.status = :status, a.updatedAt = :now
            WHERE a.organizationId = :organizationId
              AND a.id = :id
            """)
    int updateStatus(@Param("id") Long id, @Param("organizationId") Long organizationId,
                     @Param("status") Announcement.Status status, @Param("now") ZonedDateTime now);

    @Query("""
            SELECT a
            FROM Announcement a
            WHERE a.organizationId = :organizationId
              AND a.id = :id
            """)
    Optional<Announcement> findAnnouncement(@Param("id") Long id, @Param("organizationId") Long organizationId);

    /** {@code titlePattern} is a lower-case LIKE pattern (use "%" for no title filter); "!" escapes %, _ and itself. */
    @Query(value = """
            SELECT a
            FROM Announcement a
            WHERE a.organizationId = :organizationId
              AND (:category IS NULL OR a.category = :category)
              AND (:priority IS NULL OR a.priority = :priority)
              AND (:status IS NULL OR a.status = :status)
              AND LOWER(a.title) LIKE :titlePattern ESCAPE '!'
            ORDER BY a.publishedAt DESC, a.id DESC
            """, countQuery = """
            SELECT COUNT(a)
            FROM Announcement a
            WHERE a.organizationId = :organizationId
              AND (:category IS NULL OR a.category = :category)
              AND (:priority IS NULL OR a.priority = :priority)
              AND (:status IS NULL OR a.status = :status)
              AND LOWER(a.title) LIKE :titlePattern ESCAPE '!'
            """)
    Page<Announcement> searchAnnouncements(@Param("organizationId") Long organizationId,
                                           @Param("category") NotificationCategory category,
                                           @Param("priority") NotificationPriority priority,
                                           @Param("status") Announcement.Status status,
                                           @Param("titlePattern") String titlePattern, Pageable pageable);

    @Query(value = """
            SELECT a
            FROM Announcement a
            WHERE a.organizationId = :organizationId
            ORDER BY a.publishedAt DESC, a.id DESC
            """, countQuery = """
            SELECT COUNT(a)
            FROM Announcement a
            WHERE a.organizationId = :organizationId
            """)
    Page<Announcement> findAnnouncements(@Param("organizationId") Long organizationId, Pageable pageable);
}
