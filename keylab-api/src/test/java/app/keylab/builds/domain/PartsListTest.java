package app.keylab.builds.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import app.keylab.builds.domain.PartsList.Item;
import app.keylab.builds.domain.PartsList.Part;
import app.keylab.builds.domain.PartsList.Unit;

import org.junit.jupiter.api.Test;

/** US-10: BuildsDesktop's parts list for Night Thock 65, and the rows a bare build still gets. */
class PartsListTest {

    static final PartNames NAMES = new PartNames(
            new PartNames.SwitchName("Milk Yellow", "linear", "#E9C46A", new BigDecimal("50")),
            new PartNames.KeycapSetName("Navy Mustard", "pbt", "cherry", "#3D6A8C", "#1F2B45", "#F2C14E"),
            "Aluminum", "Brass", "Gasket", Map.of("lube", "Lube", "case-foam", "Case foam", "stabs", "Tuned stabs"));

    @Test
    void nightThock65AsTheDesignListsIt() {
        PartsList list = PartsList.of(new BuildVersion(1, ShareCardTest.NIGHT_THOCK, new KeycapLook("cherry", "pbt"),
                null), NAMES);

        assertThat(list.items()).containsExactly(
                new Item(Part.CASE, "65% aluminum case", 1, Unit.EACH, "Gasket mount", null),
                new Item(Part.PLATE, "Brass plate", 1, Unit.EACH, "65%", null),
                new Item(Part.PCB, "65% hot-swap PCB", 1, Unit.EACH, "required", null),
                new Item(Part.SWITCHES, "Milk Yellow switches", 72, Unit.EACH, "68 + 4 spare", null),
                new Item(Part.KEYCAPS, "Keycaps · Navy Mustard", 1, Unit.SET, "PBT · Cherry", null),
                new Item(Part.STABILIZERS, "Stabilizers", 1, Unit.SET, "3× 2u · 1× 6.25u", null),
                new Item(Part.MOD, "Light lube", 1, Unit.EACH, "mod", null),
                new Item(Part.MOD, "Case foam", 1, Unit.EACH, "mod", null),
                new Item(Part.MOD, "Tuned stabs", 1, Unit.EACH, "mod", null));
    }

    @Test
    void aBareTklBuildStillListsWhatAKeyboardNeeds() {
        Parts bare = new Parts("tkl", "bump-brown", null, List.of(), null, null, null, null, null, null);

        PartsList list = PartsList.of(new BuildVersion(1, bare, null, null),
                new PartNames(null, null, null, null, null, null));

        assertThat(list.items()).extracting(Item::part)
            .containsExactly(Part.CASE, Part.PLATE, Part.PCB, Part.SWITCHES, Part.KEYCAPS, Part.STABILIZERS);
        assertThat(list.items().get(0)).isEqualTo(new Item(Part.CASE, "TKL case", 1, Unit.EACH, "Not chosen yet", null));
        assertThat(list.items().get(1).note()).isEqualTo("Not chosen yet");
        assertThat(list.items().get(3)).isEqualTo(
                new Item(Part.SWITCHES, "Bump Brown switches", 91, Unit.EACH, "87 + 4 spare", null));
        assertThat(list.items().get(4).name()).isEqualTo("Keycaps");
        assertThat(list.items().get(5).note()).isEqualTo("4× 2u · 1× 6.25u");
    }

    @Test
    void aPcPlateAndATopMountKeepTheirFullNames() {
        Parts pc = new Parts("75", "milk-yellow", null, List.of(), null, "pc", null, "pc", "top-mount", null);
        PartNames names = new PartNames(null, null, "Polycarbonate", "PC", "Top mount", null);

        List<Item> items = PartsList.of(new BuildVersion(1, pc, null, null), names).items();

        assertThat(items.get(0).name()).isEqualTo("75% polycarbonate case");
        assertThat(items.get(0).note()).isEqualTo("Top mount");
        assertThat(items.get(1).name()).isEqualTo("Polycarbonate plate");
        assertThat(items.get(3).quantity()).isEqualTo(88);
    }
}
