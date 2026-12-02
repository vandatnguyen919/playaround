package app.keylab.moderation.queue;

import app.keylab.moderation.ReportInbox;
import app.keylab.shared.Ids;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** {@link ReportInbox} in {@code moderation.reports}. */
@Component
class JdbcReportInbox implements ReportInbox {

    private final JdbcClient jdbc;

    JdbcReportInbox(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void file(Report r) {
        jdbc.sql("""
                INSERT INTO moderation.reports (id, target_type, target_id, reason, note, reporter_id)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """)
            .params(Ids.uuidV7(), r.targetType(), r.targetId(), r.reason(), r.note(), r.reporter())
            .update();
    }
}
