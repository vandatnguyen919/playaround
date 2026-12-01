package app.keylab.community.adapter.in.web;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import app.keylab.community.domain.Links;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.ProfileEdit;
import app.keylab.community.domain.ProfileFields;
import app.keylab.community.domain.PublicTabs;
import app.keylab.community.query.ProfileOverview;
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

    /** What ME-02 takes: US-24's header fields, US-26's pin and tabs. */
    static final Set<String> FIELDS = Set.of("displayName", "username", "bio", "location", "links",
            "dailyDriverBuildId", "publicTabs", "avatarColor");
    static final Set<String> TEXT = Set.of("displayName", "username", "bio", "location");
    static final Set<String> LINKS = Set.of("website", "youtube", "instagram", "discord");
    static final Set<String> TABS = Set.of("builds", "liked", "collections", "activity");

    private ProfileJson() {
    }

    /** The header fields every view of a profile shares (PublicProfile in openapi-v1.yaml). */
    static Map<String, Object> header(Profile profile) {
        ProfileFields f = profile.fields();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", f.username());
        body.put("displayName", f.displayName());
        body.put("bio", f.bio());
        body.put("location", f.location());
        body.put("joinedAt", profile.joinedAt());
        // Pro arrives with billing (US-31).
        body.put("plan", "free");
        body.put("avatarUrl", avatarUrl(profile));
        body.put("initials", profile.initials());
        body.put("avatarColor", profile.avatarColor());
        body.put("links", links(f.links()));
        return body;
    }

    /** The {@code Me} schema: header, stats, sound signature, daily driver, badges and tabs. */
    static Map<String, Object> me(Profile profile, String email, Collection<String> roles,
            Map<String, Object> dailyDriver, ProfileOverview.Overview overview) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", profile.owner());
        body.putAll(header(profile));
        body.put("restricted", false);
        body.put("stats", overview.stats());
        body.put("soundSignature", overview.soundSignature());
        body.put("dailyDriver", dailyDriver);
        body.put("badges", overview.badges());
        body.put("publicTabs", tabs(profile.tabs()));
        if (email != null) {
            body.put("email", email);
        }
        body.put("roles", roles);
        return body;
    }

    /** A profile as a UserRef: who owns a build, who follows whom. */
    static Map<String, Object> ref(Profile profile) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("username", profile.fields().username());
        ref.put("displayName", profile.fields().displayName());
        ref.put("avatarUrl", avatarUrl(profile));
        ref.put("initials", profile.initials());
        ref.put("avatarColor", profile.avatarColor());
        return ref;
    }

    static String avatarUrl(Profile profile) {
        return profile.avatar() == null ? null : profile.avatar().url();
    }

    static Map<String, Boolean> tabs(PublicTabs tabs) {
        Map<String, Boolean> out = new LinkedHashMap<>();
        out.put("builds", tabs.builds());
        out.put("liked", tabs.liked());
        out.put("collections", tabs.collections());
        out.put("activity", tabs.activity());
        return out;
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

    /** Everything ME-02 edits, as JSON: the target a patch is merged into. */
    static JsonNode editable(ProfileEdit edit, JsonMapper json) {
        ProfileFields f = edit.fields();
        ObjectNode node = json.createObjectNode();
        node.put("displayName", f.displayName());
        node.put("username", f.username());
        node.put("bio", f.bio());
        node.put("location", f.location());
        node.set("links", json.valueToTree(links(f.links())));
        node.put("dailyDriverBuildId", edit.dailyDriver() == null ? null : edit.dailyDriver().toString());
        node.set("publicTabs", json.valueToTree(tabs(edit.tabs())));
        node.put("avatarColor", edit.avatarColor());
        return node;
    }

    /**
     * Checks a patch's names and types before it is merged: only ME-02's
     * fields; text fields strings or null; links an object of strings;
     * the pin a build id or null; the tabs an object of booleans.
     *
     * @throws ApiProblem 422 naming each field that is not
     */
    static void checkPatch(JsonNode patch) {
        List<FieldError> wrong = new ArrayList<>();
        for (Map.Entry<String, JsonNode> entry : patch.properties()) {
            String name = entry.getKey();
            JsonNode value = entry.getValue();
            if (!FIELDS.contains(name)) {
                wrong.add(new FieldError("/" + name, "unknown", "This field is not part of a profile."));
            }
            else if (name.equals("links")) {
                checkObject(value, "/links", LINKS, true, "This link is not offered.", wrong);
            }
            else if (name.equals("publicTabs")) {
                if (value.isNull()) {
                    wrong.add(new FieldError("/publicTabs", "type", "Must be an object."));
                    continue;
                }
                checkObject(value, "/publicTabs", TABS, false, "There is no such tab.", wrong);
            }
            else if (name.equals("dailyDriverBuildId")) {
                if (!value.isNull() && !(value.isString() && isUuid(value.asString()))) {
                    wrong.add(new FieldError("/dailyDriverBuildId", "type", "Must be a build id or null."));
                }
            }
            else if (name.equals("avatarColor")) {
                if (!value.isString()) {
                    wrong.add(new FieldError("/avatarColor", "type", "Must be a colour such as #FFD24D."));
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

    /** An object (or null) whose keys are known and whose values are strings (or booleans for tabs). */
    private static void checkObject(JsonNode value, String at, Set<String> keys, boolean strings,
            String unknownMessage, List<FieldError> wrong) {
        if (value.isNull()) {
            return;
        }
        if (!value.isObject()) {
            wrong.add(new FieldError(at, "type", "Must be an object or null."));
            return;
        }
        for (Map.Entry<String, JsonNode> item : value.properties()) {
            String pointer = at + "/" + item.getKey();
            JsonNode v = item.getValue();
            if (!keys.contains(item.getKey())) {
                wrong.add(new FieldError(pointer, "unknown", unknownMessage));
            }
            else if (strings && !v.isNull() && !v.isString()) {
                wrong.add(new FieldError(pointer, "type", "Must be a string or null."));
            }
            else if (!strings && !v.isBoolean()) {
                wrong.add(new FieldError(pointer, "type", "Must be true or false."));
            }
        }
    }

    private static boolean isUuid(String text) {
        try {
            UUID.fromString(text);
            return text.length() == 36;
        }
        catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /** What a merged, checked patch asks for. A removed field is null. */
    static ProfileEdit read(JsonNode merged) {
        JsonNode links = merged.path("links");
        ProfileFields fields = new ProfileFields(text(merged, "displayName"), text(merged, "username"),
                text(merged, "bio"), text(merged, "location"), new Links(text(links, "website"),
                        text(links, "youtube"), text(links, "instagram"), text(links, "discord")));
        String pin = text(merged, "dailyDriverBuildId");
        JsonNode tabs = merged.path("publicTabs");
        return new ProfileEdit(fields, pin == null ? null : UUID.fromString(pin),
                new PublicTabs(flag(tabs, "builds"), flag(tabs, "liked"), flag(tabs, "collections"),
                        flag(tabs, "activity")), text(merged, "avatarColor"));
    }

    private static boolean flag(JsonNode tabs, String tab) {
        JsonNode value = tabs.get(tab);
        return value == null || !value.isBoolean() || value.asBoolean();
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }
}
