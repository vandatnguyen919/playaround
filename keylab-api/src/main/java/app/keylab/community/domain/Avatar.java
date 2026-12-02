package app.keylab.community.domain;

import java.util.UUID;

/**
 * A member's uploaded avatar (US-25): the stored 400 px square, the upload it
 * was cut from and the crop, a square of the original image.
 */
public record Avatar(String url, UUID uploadId, Crop crop) {

    /** @param size the side of the square, in the original image's pixels */
    public record Crop(int x, int y, int size) {
    }
}
