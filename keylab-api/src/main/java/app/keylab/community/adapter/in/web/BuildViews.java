package app.keylab.community.adapter.in.web;

import java.util.LinkedHashMap;
import java.util.Map;

import app.keylab.builds.BuildSummary;

/**
 * A build on a profile or in a list, as openapi-v1.yaml's Build: the parts
 * from the builds module, the owner as a UserRef from community's profiles.
 */
final class BuildViews {

    private BuildViews() {
    }

    /**
     * @param owner the owner's UserRef
     * @param copiedFromOwner the source build owner's UserRef, or null
     */
    static Map<String, Object> build(BuildSummary b, Map<String, Object> owner, Map<String, Object> copiedFromOwner) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", b.id());
        out.put("name", b.name());
        out.put("visibility", b.visibility());
        out.put("owner", owner);
        out.put("likeCount", b.likeCount());
        if (b.copiedFrom() != null) {
            Map<String, Object> from = new LinkedHashMap<>();
            from.put("buildId", b.copiedFrom());
            if (copiedFromOwner != null) {
                from.put("owner", copiedFromOwner);
            }
            out.put("copiedFrom", from);
        }
        out.put("version", b.version());
        out.put("createdAt", b.createdAt());
        out.put("updatedAt", b.updatedAt());
        out.put("layout", b.layout());
        out.put("switch", Map.of("slug", b.switchSlug(), "variant", b.variant()));
        out.put("mods", b.mods().stream().map((m) -> {
            Map<String, Object> mod = new LinkedHashMap<>();
            mod.put("slug", m.slug());
            if (m.level() != null) {
                mod.put("level", m.level());
            }
            return mod;
        }).toList());
        if (b.keycapSet() != null) {
            Map<String, Object> keycaps = new LinkedHashMap<>();
            keycaps.put("set", b.keycapSet());
            putIfSet(keycaps, "profile", b.keycapProfile());
            putIfSet(keycaps, "material", b.keycapMaterial());
            out.put("keycaps", keycaps);
        }
        Map<String, Object> kase = new LinkedHashMap<>();
        putIfSet(kase, "material", b.caseMaterial());
        putIfSet(kase, "color", b.caseColor());
        putIfSet(kase, "plate", b.plate());
        putIfSet(kase, "mount", b.mount());
        if (!kase.isEmpty()) {
            out.put("case", kase);
        }
        putIfSet(out, "deskPad", b.deskPad());
        return out;
    }

    private static void putIfSet(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }
}
