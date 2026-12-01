package app.keylab.moderation;

import java.util.List;
import java.util.UUID;

/**
 * The community gallery's featured slots (US-20 reads them, US-42 orders
 * them). {@code community} shows them on the landing page through SOC-11.
 */
public interface FeaturedBuilds {

    /** The featured build ids, slot 1 first; at most four, empty slots left out. */
    List<UUID> inOrder();
}
