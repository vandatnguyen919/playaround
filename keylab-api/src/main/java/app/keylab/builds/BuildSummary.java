package app.keylab.builds;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A build as other modules see it: its parts by catalog slug, its owner by
 * id. {@code community} writes it out as the API's Build, with the owner's
 * username and avatar from its profiles (US-16 onwards).
 *
 * @param copiedFrom the build this one was copied from (US-15), or null
 * @param keycapSet null when none was chosen; profile and material go with it
 * @param caseMaterial null with the other case fields when no case part was chosen
 */
public record BuildSummary(UUID id, UUID ownerId, String name, String visibility, int likeCount, UUID copiedFrom,
        long version, Instant createdAt, Instant updatedAt, String layout, String switchSlug, String variant,
        List<Mod> mods, String keycapSet, String keycapProfile, String keycapMaterial, String caseMaterial,
        String caseColor, String plate, String mount, String deskPad) {

    public BuildSummary {
        mods = List.copyOf(mods);
    }

    /** @param level null for a toggle mod */
    public record Mod(String slug, String level) {
    }
}
