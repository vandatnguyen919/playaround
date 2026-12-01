package app.keylab.community.domain;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: where avatar images are uploaded and cut (US-25). The sound module, which owns uploads, answers. */
@SecondaryPort
public interface AvatarImages {

    /** A presigned upload for the member's next avatar. */
    Ticket ticket(UUID member, String contentType, Long bytes, String fileName);

    /**
     * Cuts the crop out of the member's received upload and stores it.
     *
     * @return the stored image's URL
     */
    String store(UUID member, UUID uploadId, Avatar.Crop crop);

    record Ticket(UUID uploadId, String url, Instant expiresAt, Map<String, String> headers) {
    }
}
