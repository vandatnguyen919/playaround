package app.keylab.builds.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What to buy for a build (BLD-07, US-10), in BuildsDesktop's order: case,
 * plate, PCB, switches with 4 spares, keycaps, stabilizers, then each mod.
 * A part the build has not chosen yet still has its row, noted "Not chosen
 * yet", so the list always shows what a keyboard needs. Shop links are a
 * placeholder (null) until a story adds retailers.
 */
public record PartsList(List<Item> items) {

    /** Switches bought on top of one per key, for the ones that break or go missing. */
    public static final int SPARE_SWITCHES = 4;

    static final String NOT_CHOSEN = "Not chosen yet";

    /** Keys on each layout (Keyboard.dc.html's 65% has 68). */
    private static final Map<String, Integer> KEYS = Map.of("60", 61, "65", 68, "75", 84, "tkl", 87, "full", 104);

    /** Stabilized keys on each layout: the 2u keys, then the space bar. */
    private static final Map<String, String> STABS = Map.of("60", "4× 2u · 1× 6.25u", "65", "3× 2u · 1× 6.25u",
            "75", "3× 2u · 1× 6.25u", "tkl", "4× 2u · 1× 6.25u", "full", "7× 2u · 1× 6.25u");

    /** caseParts.ts PLATE_FULL: a plate's name in full where the catalog shortens it. */
    private static final Map<String, String> PLATE_FULL = Map.of("alu", "Aluminum", "pc", "Polycarbonate");

    private static final Map<String, String> PROFILES = Map.of("cherry", "Cherry", "oem", "OEM", "sa", "SA", "xda",
            "XDA");

    public enum Part {
        CASE, PLATE, PCB, SWITCHES, KEYCAPS, STABILIZERS, MOD;

        public String wire() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Unit {
        EACH, SET;

        public String wire() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param note the short line on the right: the mount, the layout, the spares
     * @param shopUrl null until shops are added
     */
    public record Item(Part part, String name, int quantity, Unit unit, String note, String shopUrl) {
    }

    public PartsList {
        items = List.copyOf(items);
    }

    public static PartsList of(BuildVersion version, PartNames names) {
        Parts parts = version.parts();
        String layout = ShareCard.layoutLabel(parts.layout());
        List<Item> items = new ArrayList<>();

        String material = parts.caseMaterial() == null ? null
                : named(names.caseMaterial(), parts.caseMaterial()).toLowerCase(Locale.ROOT);
        String mount = parts.mount() == null ? null : mountName(named(names.mount(), parts.mount()));
        items.add(one(Part.CASE, String.join(" ", nonEmpty(layout, material, "case")),
                mount != null ? mount : NOT_CHOSEN));

        items.add(parts.plate() == null ? one(Part.PLATE, "Plate", NOT_CHOSEN)
                : one(Part.PLATE, PLATE_FULL.getOrDefault(parts.plate(), named(names.plate(), parts.plate()))
                        + " plate", layout));

        items.add(one(Part.PCB, String.join(" ", nonEmpty(layout, "hot-swap PCB")), "required"));

        int keys = KEYS.getOrDefault(parts.layout(), 68);
        String switchName = names.switchPart() != null ? names.switchPart().name()
                : ShareCard.titleCase(parts.switchSlug());
        items.add(new Item(Part.SWITCHES, switchName + " switches", keys + SPARE_SWITCHES, Unit.EACH,
                keys + " + " + SPARE_SWITCHES + " spare", null));

        if (parts.keycapSet() == null) {
            items.add(set(Part.KEYCAPS, "Keycaps", NOT_CHOSEN));
        }
        else {
            PartNames.KeycapSetName set = names.keycapSet();
            String setName = set != null ? set.name() : ShareCard.titleCase(parts.keycapSet());
            KeycapLook look = version.keycaps();
            String keycapMaterial = look != null && look.material() != null ? look.material()
                    : set != null ? set.material() : null;
            String profile = look != null && look.profile() != null ? look.profile()
                    : set != null ? set.profile() : null;
            String note = String.join(" · ", nonEmpty(
                    keycapMaterial == null ? null : keycapMaterial.toUpperCase(Locale.ROOT),
                    profile == null ? null : PROFILES.getOrDefault(profile, ShareCard.titleCase(profile))));
            items.add(set(Part.KEYCAPS, "Keycaps · " + setName, note));
        }

        items.add(set(Part.STABILIZERS, "Stabilizers", STABS.getOrDefault(parts.layout(), STABS.get("65"))));

        for (Parts.ModChoice mod : parts.mods()) {
            items.add(one(Part.MOD, modName(mod, names), "mod"));
        }
        return new PartsList(items);
    }

    /** "Light lube" for a level mod, the mod's name for a toggle mod (savedBuild.ts modNames). */
    static String modName(Parts.ModChoice mod, PartNames names) {
        String name = named(names.mods().get(mod.slug()), mod.slug());
        if (mod.level() == null || mod.level().isEmpty()) {
            return name;
        }
        return Character.toUpperCase(mod.level().charAt(0)) + mod.level().substring(1) + " "
                + name.toLowerCase(Locale.ROOT);
    }

    /** "Gasket" becomes "Gasket mount"; "Top mount" stays. */
    static String mountName(String name) {
        return name.toLowerCase(Locale.ROOT).endsWith("mount") ? name : name + " mount";
    }

    private static String named(String name, String slug) {
        return name != null ? name : ShareCard.titleCase(slug);
    }

    private static Item one(Part part, String name, String note) {
        return new Item(part, name, 1, Unit.EACH, note, null);
    }

    private static Item set(Part part, String name, String note) {
        return new Item(part, name, 1, Unit.SET, note, null);
    }

    private static List<String> nonEmpty(String... values) {
        List<String> out = new ArrayList<>();
        for (String v : values) {
            if (v != null && !v.isEmpty()) {
                out.add(v);
            }
        }
        return out;
    }
}
