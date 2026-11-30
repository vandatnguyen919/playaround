package app.keylab.builds.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** US-11: the share card says what the web app's BuildCard says. */
class ShareCardTest {

    static final Parts NIGHT_THOCK = new Parts("65", "milk-yellow", "lubed",
            List.of(new Parts.ModChoice("lube", "light"), new Parts.ModChoice("case-foam", null),
                    new Parts.ModChoice("stabs", null)),
            "navy-sun", "alu", "#2b4677", "brass", "gasket", "sky");

    static BuildVersion version(Parts parts) {
        return new BuildVersion(1, parts, null, null);
    }

    @Test
    void namedPartsAndTheSetsColourway() {
        PartNames names = new PartNames(
                new PartNames.SwitchName("Milk Yellow", "linear", "#E9C46A", new BigDecimal("50")),
                new PartNames.KeycapSetName("Navy Mustard", "pbt", "cherry", "#3D6A8C", "#1F2B45", "#F2C14E"),
                "Aluminum", "Brass", "Gasket", Map.of("lube", "Lube"));

        ShareCard card = ShareCard.of("Night Thock 65", version(NIGHT_THOCK), names);

        assertThat(card.name()).isEqualTo("Night Thock 65");
        assertThat(card.layoutLabel()).isEqualTo("65%");
        assertThat(card.switchName()).isEqualTo("Milk Yellow");
        assertThat(card.stemHex()).isEqualTo("#E9C46A");
        assertThat(card.keycaps()).isEqualTo("Navy Mustard");
        assertThat(card.mods()).isEqualTo("3 applied");
        assertThat(card.caseLine()).isEqualTo("Alu, gasket");
        assertThat(card.caseHex()).isEqualTo("#2B4677");
        assertThat(card.plateHex()).isEqualTo("#A9873A");
        assertThat(card.alphaHex()).isEqualTo("#3D6A8C");
    }

    @Test
    void partsTheCatalogNoLongerNamesFallBackToTheirSlugs() {
        Parts bare = new Parts("tkl", "bump-brown", null, List.of(), "cream-ink", null, null, null, null, null);

        ShareCard card = ShareCard.of("Studio", version(bare), new PartNames(null, null, null, null, null, null));

        assertThat(card.layoutLabel()).isEqualTo("TKL");
        assertThat(card.switchName()).isEqualTo("Bump Brown");
        assertThat(card.keycaps()).isEqualTo("Cream Ink");
        assertThat(card.mods()).isEqualTo("Stock");
        assertThat(card.caseLine()).isEqualTo("Stock");
        // Keyboard.dc.html's default board.
        assertThat(card.alphaHex()).isEqualTo(ShareCard.ALPHA);
        assertThat(card.caseHex()).isEqualTo(ShareCard.CASE);
        assertThat(card.stemHex()).isEqualTo(ShareCard.STEM);
    }

    @Test
    void theCaseLineUsesTheShortWords() {
        Parts pc = new Parts("65", "milk-yellow", null, List.of(), null, "pc", null, null, "top-mount", null);
        PartNames names = new PartNames(null, null, "Polycarbonate", null, "Top mount", null);
        assertThat(ShareCard.of("PC", version(pc), names).caseLine()).isEqualTo("PC, top");
    }

    @Test
    void layoutLabels() {
        assertThat(List.of("60", "75", "full", "tkl").stream().map(ShareCard::layoutLabel))
            .containsExactly("60%", "75%", "100%", "TKL");
    }
}
