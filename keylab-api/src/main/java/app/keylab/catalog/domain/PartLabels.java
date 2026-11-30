package app.keylab.catalog.domain;

import app.keylab.catalog.CatalogApi.PartNames;
import app.keylab.catalog.CatalogApi.PartsChoice;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Outbound port: the names and colours of a build's parts, retired ones
 * included (US-10, US-11).
 */
@SecondaryPort
public interface PartLabels {

    PartNames names(PartsChoice parts);
}
