package app.keylab.community.adapter.out.catalog;

import java.util.List;

import app.keylab.catalog.SwitchCards;
import app.keylab.community.domain.KnownSwitches;

import org.springframework.stereotype.Component;

/** {@link KnownSwitches} through the catalog's {@link SwitchCards}. */
@Component
class CatalogKnownSwitches implements KnownSwitches {

    private final SwitchCards cards;

    CatalogKnownSwitches(SwitchCards cards) {
        this.cards = cards;
    }

    @Override
    public boolean isPublished(String slug) {
        return !cards.bySlug(List.of(slug)).isEmpty();
    }
}
