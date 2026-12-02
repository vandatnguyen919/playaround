package app.keylab.community.application;

import java.util.UUID;

import app.keylab.community.domain.Activities;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The activity timeline's writes (SOC-06), from other modules' events and community's own. */
@PrimaryPort
@Service
public class RecordActivity {

    private final Activities activities;

    RecordActivity(Activities activities) {
        this.activities = activities;
    }

    /** A build went public: on the timeline once. */
    @Transactional
    public void published(UUID owner, UUID buildId) {
        activities.add(owner, "published", "build", buildId.toString());
    }
}
