package app.keylab.community.adapter.out.moderation;

import java.util.UUID;

import app.keylab.community.domain.ReportQueue;
import app.keylab.moderation.ReportInbox;

import org.springframework.stereotype.Component;

/** {@link ReportQueue} through moderation's {@link ReportInbox}. */
@Component
class ModerationReportQueue implements ReportQueue {

    private final ReportInbox inbox;

    ModerationReportQueue(ReportInbox inbox) {
        this.inbox = inbox;
    }

    @Override
    public void file(UUID reporter, String targetType, UUID targetId, String reason, String note) {
        inbox.file(new ReportInbox.Report(reporter, targetType, targetId, reason, note));
    }
}
