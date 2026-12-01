package app.keylab.backoffice;

import java.util.Set;
import java.util.UUID;

/**
 * Members an admin suspended (US-41 writes them). {@code community} leaves
 * their builds out of the gallery (US-20).
 */
public interface SuspendedMembers {

    /** Everyone suspended right now. */
    Set<UUID> ids();
}
