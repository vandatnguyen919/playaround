package app.keylab.builds.domain;

/**
 * A build's share card as drawn (BLD-08, US-11).
 *
 * @param version the build's row version, sent as the ETag
 */
public record ShareImage(byte[] png, long version, boolean isPublic) {
}
