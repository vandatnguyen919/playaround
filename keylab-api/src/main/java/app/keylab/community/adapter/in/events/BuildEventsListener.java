package app.keylab.community.adapter.in.events;

import app.keylab.builds.BuildPublished;
import app.keylab.builds.BuildWithdrawn;
import app.keylab.community.application.ClearDailyDriver;
import app.keylab.community.application.RecordActivity;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * The builds module's events. A build that went private or was deleted can
 * no longer be anyone's daily driver (BLD-05, US-26); a build that went
 * public goes on its owner's timeline (US-17). Runs after the builds
 * transaction commits, in its own; the event publication registry retries it
 * if it fails.
 */
@Component
class BuildEventsListener {

    private final ClearDailyDriver clearDailyDriver;
    private final RecordActivity recordActivity;

    BuildEventsListener(ClearDailyDriver clearDailyDriver, RecordActivity recordActivity) {
        this.clearDailyDriver = clearDailyDriver;
        this.recordActivity = recordActivity;
    }

    /** A build went public: it shows on its owner's activity timeline (SOC-06, US-17). */
    @ApplicationModuleListener
    void on(BuildPublished event) {
        recordActivity.published(event.ownerId(), event.buildId());
    }

    @ApplicationModuleListener
    void on(BuildWithdrawn event) {
        clearDailyDriver.of(event.ownerId(), event.buildId());
    }
}
