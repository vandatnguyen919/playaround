package app.keylab.community.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What a member writes on a collection (US-22): a name of 1 to 60
 * characters, a description of up to 160 or none, and public or private.
 */
public record CollectionFields(String name, String description, String visibility) {

    private static final Set<String> VISIBILITIES = Set.of("public", "private");

    public CollectionFields {
        name = name == null ? null : name.strip();
        description = description == null || description.isBlank() ? null : description.strip();
    }

    /** @throws InvalidCollection listing every rule broken */
    public CollectionFields checked() {
        List<Violation> out = new ArrayList<>();
        if (name == null || name.isEmpty()) {
            out.add(new Violation("/name", "required", "Give the collection a name."));
        }
        else if (name.codePointCount(0, name.length()) > 60) {
            out.add(new Violation("/name", "too_long", "Keep the name to 60 characters."));
        }
        if (description != null && description.codePointCount(0, description.length()) > 160) {
            out.add(new Violation("/description", "too_long", "Keep the description to 160 characters."));
        }
        if (!VISIBILITIES.contains(visibility)) {
            out.add(new Violation("/visibility", "invalid", "Choose public or private."));
        }
        if (!out.isEmpty()) {
            throw new InvalidCollection(out);
        }
        return this;
    }
}
