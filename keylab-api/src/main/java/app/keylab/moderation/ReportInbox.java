package app.keylab.moderation;

import java.util.UUID;

/**
 * Where members' reports land (US-23): the moderation queue an editor works
 * through (ADM-09, US-42). {@code community} files them for SOC-12; the
 * reporter is never shown to the person reported.
 */
public interface ReportInbox {

    /** A report on a build (by its id) or a profile (by its owner's id). */
    record Report(UUID reporter, String targetType, UUID targetId, String reason, String note) {
    }

    /** Files the report once: the same reporter and target while it is open changes nothing. */
    void file(Report report);
}
