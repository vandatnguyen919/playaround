package app.keylab.community.domain;

import java.util.UUID;

/** No build the member may see has this id (SOC-09). */
public class BuildNotFound extends CommunityException {

    public BuildNotFound(UUID id) {
        super("No build " + id);
    }
}
