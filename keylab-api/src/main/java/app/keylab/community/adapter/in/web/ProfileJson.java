package app.keylab.community.adapter.in.web;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.keylab.community.domain.Links;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.ProfileFields;
import app.keylab.shared.problem.ApiProblem;
import app.keylab.shared.problem.FieldError;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The JSON of ME-01 and ME-02: a profile as the {@code Me} schema has it, and
 * the editable fields as the target of a JSON Merge Patch.
 */
final class ProfileJson {

    /** What ME-02 takes in US-24. */
    static final Set<String> FIELDS = Set.of("displayName", "username", "bio", "location", "links");
    /** In ME-02's schema, but their rules come with US-26. */
    static final Set<String> LATER = Set.of("dailyDriverBuildId", "publicTabs");
    static final Set<String> LINKS = Set.of("website", "youtube", "instagram", "discord");

    private ProfileJson() {
    }

    /** The {@code Me} schema, with what US-24 knows; stats, daily driver and badges arrive with US-16 and US-26. */
    static Map<String, Object> me(Profile profile, String email, Collection<String> roles) {
        ProfileFields f = profile.fields();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", profile.owner());
        body.put("username", f.username());
        body.put("displayName", f.displayName());
        body.put("bio", f.bio());
        body.put("location", f.location());
        body.put("joinedAt", profile.joinedAt());
        // Pro arrives with billing (US-31).
        body.put("plan", "free");
        body.put("avatarUrl", null);
        body.put("initials", profile.initials());
        body.put("avatarColor", profile.avatarColor());
        body.put("links", links(f.links()));
        body.put("restricted", false);
        if (email != null) {
            body.put("email", email);
        }
        body.put("roles", roles);
        return body;
    }

    private static Map<String, String> links(Links links) {
        Map<String, String> out = new LinkedHashMap<>();
        putIfSet(out, "website", links.website());
        putIfSet(out, "youtube", links.youtube());
        putIfSet(out, "instagram", links.instagram());
        putIfSet(out, "discord", links.discord());
        return out;
    }

    private static void putIfSet(Map<String, String> map, String key, String value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    /** The editable fields as JSON, the target a patch is merged into. */
    static JsonNode editable(ProfileFields f, JsonMapper json) {
        ObjectNode node = json.createObjectNode();
        node.put("displayName", f.displayName());
        node.put("username", f.username());
        node.put("bio", f.bio());
        node.put("location", f.location());
        node.set("links", json.valueToTree(links(f.links())));
        return node;
    }

    /**
     * Checks a patch's names and types before it is merged: only US-24's
     * fields, strings or null, links an object.
     *
     * @throws ApiProblem 422 naming each field that is not
     */
    static void checkPatch(JsonNode patch) {
        List<FieldError> wrong = new ArrayList<>();
        for (Map.Entry<String, JsonNode> entry : patch.properties()) {
            String name = entry.getKey();
            JsonNode value = entry.getValue();
            if (LATER.contains(name)) {
                wrong.add(new FieldError("/" + name, "not_editable_yet", "This can't be changed yet."));
            }
            else if (!FIELDS.contains(name)) {
                wrong.add(new FieldError("/" + name, "unknown", "This field is not part of a profile."));
            }
            else if (name.equals("links")) {
                if (value.isNull()) {
                    continue;
                }
                if (!value.isObject()) {
                    wrong.add(new FieldError("/links", "type", "Must be an object or null."));
                    continue;
                }
                for (Map.Entry<String, JsonNode> link : value.properties()) {
                    String pointer = "/links/" + link.getKey();
                    if (!LINKS.contains(link.getKey())) {
                        wrong.add(new FieldError(pointer, "unknown", "This link is not offered."));
                    }
                    else if (!link.getValue().isNull() && !link.getValue().isString()) {
                        wrong.add(new FieldError(pointer, "type", "Must be a string or null."));
                    }
                }
            }
            else if (!value.isNull() && !value.isString()) {
                wrong.add(new FieldError("/" + name, "type", "Must be a string or null."));
            }
        }
        if (!wrong.isEmpty()) {
            throw ApiProblem.validation(wrong);
        }
    }

    /** The fields of a merged, checked patch. A removed field is null. */
    static ProfileFields read(JsonNode merged) {
        JsonNode links = merged.path("links");
        return new ProfileFields(text(merged, "displayName"), text(merged, "username"), text(merged, "bio"),
                text(merged, "location"), new Links(text(links, "website"), text(links, "youtube"),
                        text(links, "instagram"), text(links, "discord")));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }
}
