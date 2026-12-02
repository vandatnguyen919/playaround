package app.keylab.sound;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import app.keylab.shared.problem.ApiProblem;

/**
 * The direct calls other modules may make into sound. Uploads live here
 * (modulith-plan.md: sound owns uploads), and a switch photo arrives through
 * one too (ADM-02 {@code photoUploadId}, US-38).
 */
public interface SoundApi {

    /**
     * Takes a received {@code switch_photo} upload, checks it is a square PNG
     * or JPG of at least 800 px, stores it content-addressed and marks the
     * upload used.
     *
     * @param pointer the JSON pointer of the field that named the upload, for the 422
     * @return the photo's public URL
     * @throws ApiProblem 422 validation_failed with one error at {@code pointer}
     */
    String usePhoto(UUID uploadId, String pointer);

    /**
     * A presigned upload for a member's avatar (ME-04, US-25): PNG or JPG,
     * under 10 MB.
     *
     * @throws ApiProblem 422 validation_failed (content type, size or file name)
     */
    UploadTicket avatarTicket(UUID member, String contentType, Long bytes, String fileName);

    /**
     * Takes the member's received avatar upload, checks it is a PNG or JPG of
     * at least 400 × 400 px, cuts out the square crop, scales it to 400 px,
     * stores it as a PNG and marks the upload used.
     *
     * @return the avatar's public URL
     * @throws ApiProblem 422 validation_failed at /uploadId or /crop
     */
    String useAvatar(UUID uploadId, UUID member, int x, int y, int size);

    /** UploadTicket in openapi-v1.yaml: where to PUT the file, until when, with which headers. */
    record UploadTicket(UUID uploadId, String url, Instant expiresAt, Map<String, String> headers) {
    }
}
