package app.keylab.builds.domain;

import java.math.BigDecimal;
import java.util.Map;

/**
 * What the catalog calls a build's parts, retired ones included (US-10,
 * US-11). A part left out of the build, or one the catalog never had, is null.
 *
 * @param mods each known mod's name by slug
 */
public record PartNames(SwitchName switchPart, KeycapSetName keycapSet, String caseMaterial, String plate,
        String mount, Map<String, String> mods) {

    public PartNames {
        mods = mods == null ? Map.of() : Map.copyOf(mods);
    }

    /**
     * @param type linear, tactile, clicky or silent
     * @param stemColor {@code #RRGGBB}, or null
     * @param forceG null when not known
     */
    public record SwitchName(String name, String type, String stemColor, BigDecimal forceG) {
    }

    /** A keycap set's name, make and colourway ({@code #RRGGBB} each). */
    public record KeycapSetName(String name, String material, String profile, String alphaHex, String modHex,
            String accentHex) {
    }
}
