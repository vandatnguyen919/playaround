package app.keylab.catalog;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Switches by slug as cards show them (SwitchSummary in openapi-v1.yaml).
 * {@code community} names the switches of a member's sound signature with it
 * (US-16). A switch that was published once is named even after it is
 * pulled, since saved builds keep it; a draft or unknown slug is left out.
 */
public interface SwitchCards {

    List<SwitchCard> bySlug(Collection<String> slugs);

    /**
     * @param type linear, tactile, clicky or silent
     * @param profile deep, poppy, clacky or muted
     */
    record SwitchCard(UUID id, String slug, String name, String brand, String type, String profile,
            String stemColor, BigDecimal forceG, BigDecimal actuationMm, BigDecimal travelMm, String soundStatus) {
    }
}
