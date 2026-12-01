package app.keylab.community.adapter.in.events;

import app.keylab.builds.BuildWithdrawn;
import app.keylab.community.application.ClearDailyDriver;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * The builds module's events. A build that went private or was deleted can
 * no longer be anyone's daily driver (BLD-05, US-26). Runs after the builds
 * transaction commits, in its own; the event publication registry retries it
 * if it fails.
 */
@Component
class BuildEventsListener {

    private final ClearDailyDriver clearDailyDriver;

    BuildEventsListener(ClearDailyDriver clearDailyDriver) {
        this.clearDailyDriver = clearDailyDriver;
    }

    @ApplicationModuleListener
    void on(BuildWithdrawn event) {
        clearDailyDriver.of(event.ownerId(), event.buildId());
    }
}
