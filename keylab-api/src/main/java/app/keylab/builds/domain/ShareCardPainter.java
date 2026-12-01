package app.keylab.builds.domain;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: draws a {@link ShareCard} as a PNG (BLD-08, US-11). */
@SecondaryPort
public interface ShareCardPainter {

    byte[] png(ShareCard card);
}
