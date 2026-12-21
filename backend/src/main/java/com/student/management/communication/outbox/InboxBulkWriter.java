package com.student.management.communication.outbox;

import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.enums.NotificationSourceType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Inserts a whole chunk of inbox rows in ONE statement (multi-row VALUES). On PostgreSQL the statement
 * adds ON CONFLICT DO NOTHING so a concurrent duplicate can never fail the chunk; H2 (tests) runs the same
 * statement without it, because callers already filter out recipients that exist.
 * Joins the caller's transaction, so inbox rows and the job checkpoint commit together.
 */
@Component
@RequiredArgsConstructor
public class InboxBulkWriter {
    public record Header(Long organizationId, NotificationSourceType sourceType, Long sourceId, String eventCode,
                         String title, NotificationCategory category, NotificationPriority priority,
                         String actionUrl, Long actorUserId) {}

    public record Row(Long recipientUserId, String message) {}

    private static final String INSERT = """
            INSERT INTO comm_user_notifications
                (organization_id, recipient_user_id, source_type, source_id, event_code, title, message,
                 category, priority, action_url, is_read, created_at, updated_at, created_by, updated_by)
            VALUES\s""";
    private static final String ROW = "(?,?,?,?,?,?,?,?,?,?,FALSE,?,?,?,?)";

    private final JdbcTemplate jdbc;
    private volatile Boolean postgres;

    public int insert(Header header, List<Row> rows) {
        if (rows.isEmpty()) return 0;
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        StringBuilder sql = new StringBuilder(INSERT);
        List<Object> args = new ArrayList<>(rows.size() * 14);
        for (int i = 0; i < rows.size(); i++) {
            sql.append(i == 0 ? ROW : "," + ROW);
            Row row = rows.get(i);
            args.add(header.organizationId());
            args.add(row.recipientUserId());
            args.add(header.sourceType().name());
            args.add(header.sourceId());
            args.add(header.eventCode());
            args.add(header.title());
            args.add(row.message());
            args.add(header.category().name());
            args.add(header.priority().name());
            args.add(header.actionUrl());
            args.add(now);
            args.add(now);
            args.add(header.actorUserId());
            args.add(header.actorUserId());
        }
        if (isPostgres()) sql.append(" ON CONFLICT DO NOTHING");
        return jdbc.update(sql.toString(), args.toArray());
    }

    private boolean isPostgres() {
        if (postgres == null) {
            postgres = Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) connection ->
                    connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT).contains("postgres")));
        }
        return postgres;
    }
}
