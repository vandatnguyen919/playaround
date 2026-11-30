package app.keylab.builds.application;

import java.util.LinkedHashMap;
import java.util.UUID;

import app.keylab.builds.domain.Build;
import app.keylab.builds.domain.BuildNotFound;
import app.keylab.builds.domain.Builds;
import app.keylab.builds.domain.PartsCatalog;
import app.keylab.builds.domain.ShareCard;
import app.keylab.builds.domain.ShareCardPainter;
import app.keylab.builds.domain.ShareImage;
import app.keylab.builds.domain.Visibility;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import org.springframework.stereotype.Service;

/**
 * BLD-08 (US-11): a build's share card as a PNG, for the same people as
 * BLD-03 (a public build for anyone, a private one for its owner, 404
 * otherwise). The image is drawn on the first request and kept until the
 * build changes: the key is the build id and its row version, which every
 * rename, visibility change and new save moves on. Up to {@value #KEPT}
 * images are kept in memory; one that falls out is drawn again.
 */
@PrimaryPort
@Service
public class ShareImages {

    static final int KEPT = 256;

    private final Builds builds;
    private final PartsCatalog catalog;
    private final ShareCardPainter painter;
    /** In access order, so the first key is the one used longest ago. */
    private final LinkedHashMap<String, byte[]> drawn = new LinkedHashMap<>(64, 0.75f, true);

    ShareImages(Builds builds, PartsCatalog catalog, ShareCardPainter painter) {
        this.builds = builds;
        this.catalog = catalog;
        this.painter = painter;
    }

    /** @throws BuildNotFound for an unknown, deleted, or someone else's private build */
    public ShareImage image(UUID viewer, UUID id) {
        Build build = builds.load(id)
            .filter((b) -> b.visibility() == Visibility.PUBLIC || b.isOwnedBy(viewer))
            .orElseThrow(BuildNotFound::new);
        String key = id + ":" + build.version();
        byte[] png;
        synchronized (drawn) {
            png = drawn.get(key);
        }
        if (png == null) {
            png = painter.png(ShareCard.of(build.name(), build.current(), catalog.names(build.current().parts())));
            synchronized (drawn) {
                drawn.put(key, png);
                if (drawn.size() > KEPT) {
                    drawn.remove(drawn.keySet().iterator().next());
                }
            }
        }
        return new ShareImage(png, build.version(), build.visibility() == Visibility.PUBLIC);
    }
}
