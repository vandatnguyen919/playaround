package app.keylab.community.domain;

import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: hands a member's report to the moderation queue (US-23). The moderation module answers. */
@SecondaryPort
public interface ReportQueue {

    /** @param targetId a build's id, or a profile owner's id */
    void file(UUID reporter, String targetType, UUID targetId, String reason, String note);
}
