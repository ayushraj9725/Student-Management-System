package com.student.management.communication.entity;

import com.student.management.communication.api.AudienceTargetType;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.ZonedDateTime;

@Entity
@Table(name = "comm_announcements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Announcement extends TenantScopedEntity {
    public enum Status { PROCESSING, COMPLETED, PARTIAL_FAILURE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private NotificationCategory category;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationPriority priority = NotificationPriority.NORMAL;

    @Column(name = "action_url", length = 500)
    private String actionUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "audience_type", nullable = false, length = 50)
    private AudienceTargetType audienceType;

    @Builder.Default
    @Column(name = "audience_targets_json", nullable = false, columnDefinition = "TEXT")
    private String audienceTargetsJson = "[]";

    @Builder.Default
    @Column(name = "channels_json", nullable = false, columnDefinition = "TEXT")
    private String channelsJson = "[\"IN_APP\"]";

    @Column(name = "total_recipients", nullable = false)
    private int totalRecipients;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Status status = Status.PROCESSING;

    @Column(name = "published_by", nullable = false, updatable = false)
    private Long publishedBy;

    @Builder.Default
    @Column(name = "published_at", nullable = false, updatable = false)
    private ZonedDateTime publishedAt = ZonedDateTime.now();
}
