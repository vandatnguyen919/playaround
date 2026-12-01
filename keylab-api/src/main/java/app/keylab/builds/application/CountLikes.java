package app.keylab.builds.application;

import java.util.UUID;

import app.keylab.builds.domain.Builds;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** US-21: community owns likes; builds keeps their count to sort the gallery by. */
@PrimaryPort
@Service
public class CountLikes {

    private final Builds builds;

    CountLikes(Builds builds) {
        this.builds = builds;
    }

    @Transactional
    public void set(UUID buildId, int count) {
        builds.setLikeCount(buildId, Math.max(0, count));
    }
}
