package app.keylab.builds.adapter.in.web;

import app.keylab.builds.application.ShareImages;
import app.keylab.builds.domain.ShareImage;
import app.keylab.shared.UserId;
import app.keylab.shared.concurrency.ETags;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * BLD-08 (US-11): the share card as {@code image/png}, for the same people as
 * BLD-03. The ETag is the build's row version, so the image changes with any
 * rename or save; {@code no-cache} makes a cache ask again each time (a
 * {@code 304} when nothing changed), so going private or a delete shows at once.
 */
@RestController
class ShareImageController {

    private final ShareImages images;

    ShareImageController(ShareImages images) {
        this.images = images;
    }

    @GetMapping(value = "/v1/builds/{id}/share-image", produces = MediaType.IMAGE_PNG_VALUE)
    ResponseEntity<byte[]> get(@PathVariable String id, @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = "If-None-Match", required = false) String ifNoneMatch) {
        ShareImage image = images.image(jwt == null ? null : UserId.of(jwt).value(), BuildController.parse(id));
        String etag = ETags.of(image.version());
        CacheControl cache = image.isPublic() ? CacheControl.noCache().cachePublic()
                : CacheControl.noCache().cachePrivate();
        if (etag.equals(ifNoneMatch)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).cacheControl(cache).eTag(etag).build();
        }
        return ResponseEntity.ok()
            .cacheControl(cache)
            .eTag(etag)
            .contentType(MediaType.IMAGE_PNG)
            .body(image.png());
    }
}
