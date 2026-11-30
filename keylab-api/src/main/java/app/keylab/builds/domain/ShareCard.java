package app.keylab.builds.domain;

import java.util.Locale;
import java.util.Map;

/**
 * What a build's share card shows (US-11, BuildCard.dc.html, share variant):
 * the name, the layout, the keyboard in the build's colours, and four tiles
 * (switch, keycaps, mods, case). Words follow the web app's BuildCard, so the
 * image and the page say the same thing.
 *
 * @param layoutLabel "65%", "TKL" or "100%"
 * @param plateHex the plate's own colour; the painter darkens it as the preview does
 */
public record ShareCard(String name, String layoutLabel, String switchName, String stemHex, String keycaps,
        String mods, String caseLine, String alphaHex, String modHex, String accentHex, String caseHex,
        String plateHex) {

    /** Keyboard.dc.html's default board: Navy Mustard keys on a navy case and a brass plate. */
    static final String ALPHA = "#3D6A8C";
    static final String MOD = "#1F2B45";
    static final String ACCENT = "#F2C14E";
    static final String CASE = "#2B4677";
    static final String PLATE = "#A9873A";
    static final String STEM = "#E9C46A";

    /** caseParts.ts PLATE_HEX. */
    private static final Map<String, String> PLATES = Map.of("alu", "#8D96A6", "brass", "#A9873A", "fr4",
            "#2E2C2A", "pc", "#C9D2DE", "pom", "#E8E6E1");

    public static ShareCard of(String name, BuildVersion version, PartNames names) {
        Parts parts = version.parts();
        PartNames.SwitchName sw = names.switchPart();
        PartNames.KeycapSetName set = names.keycapSet();
        String keycaps = parts.keycapSet() == null ? "Stock"
                : set != null ? set.name() : titleCase(parts.keycapSet());
        int modCount = parts.mods().size();
        boolean colourway = set != null && set.alphaHex() != null && set.modHex() != null && set.accentHex() != null;
        return new ShareCard(name, layoutLabel(parts.layout()),
                sw != null ? sw.name() : titleCase(parts.switchSlug()),
                sw != null && sw.stemColor() != null ? sw.stemColor() : STEM,
                keycaps,
                modCount == 0 ? "Stock" : modCount + " applied",
                caseLine(parts, names),
                colourway ? set.alphaHex() : ALPHA,
                colourway ? set.modHex() : MOD,
                colourway ? set.accentHex() : ACCENT,
                parts.caseColor() != null ? parts.caseColor() : CASE,
                parts.plate() != null ? PLATES.getOrDefault(parts.plate(), "#8D96A6") : PLATE);
    }

    /** "65%", "TKL", "100%" (savedBuild.ts layoutLabel). */
    static String layoutLabel(String layout) {
        if (layout == null) {
            return "";
        }
        return switch (layout) {
            case "tkl" -> "TKL";
            case "full" -> "100%";
            default -> layout + "%";
        };
    }

    /** BuildsDesktop's short case words ("Alu, gasket", "PC, tray"). */
    private static final Map<String, String> SHORT_MATERIALS = Map.of("alu", "Alu", "pc", "PC");

    /** "Alu, gasket": the case material and the mount, as BuildsDesktop's short line. */
    static String caseLine(Parts parts, PartNames names) {
        String material = parts.caseMaterial() == null ? null
                : SHORT_MATERIALS.getOrDefault(parts.caseMaterial(),
                        names.caseMaterial() != null ? names.caseMaterial() : titleCase(parts.caseMaterial()));
        String mount = parts.mount() == null ? null
                : (names.mount() != null ? names.mount() : titleCase(parts.mount())).toLowerCase(Locale.ROOT)
                    .replaceFirst(" mount$", "");
        if (material != null && mount != null) {
            return material + ", " + mount;
        }
        if (material != null) {
            return material;
        }
        return mount != null ? titleCase(mount) : "Stock";
    }

    /** "milk-yellow" to "Milk Yellow", for a part the catalog no longer names. */
    static String titleCase(String slug) {
        if (slug == null || slug.isBlank()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String word : slug.split("[-_\s]+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
