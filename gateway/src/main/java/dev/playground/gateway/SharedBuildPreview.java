package dev.playground.gateway;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * KeyLab's shared build link, /keylab/b/{id} (US-09). Chat apps and social
 * sites read a link's preview from the HTML and never run the SPA, so the
 * gateway writes the build's name and share image (BLD-08) into index.html.
 * It asks keylab-api for the build as a guest (BLD-03, no token relayed), so
 * a private, deleted or unknown build gets the plain page and nothing leaks.
 * Any failure also serves the plain page: the SPA still shows the build.
 */
final class SharedBuildPreview {

    /** keylab-api's build ids are UUIDs; anything else is not looked up. */
    private static final Pattern ID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private static final Duration LOOKUP_TIMEOUT = Duration.ofSeconds(2);

    private static final String DESCRIPTION = "A keyboard build you can hear. Open it and press any key.";

    /** Read on every request, so a new web build shows without a restart. */
    private final Resource index;

    private final WebClient keylabApi;

    private final String appUrl;

    SharedBuildPreview(Resource index, WebClient keylabApi, String appUrl) {
        this.index = index;
        this.keylabApi = keylabApi;
        this.appUrl = appUrl.endsWith("/") ? appUrl.substring(0, appUrl.length() - 1) : appUrl;
    }

    Mono<ServerResponse> handle(ServerRequest request) {
        if (!index.exists()) {
            return ServerResponse.notFound().build();
        }
        String id = request.pathVariable("id");
        Mono<String> html = Mono.fromCallable(this::readIndex).subscribeOn(Schedulers.boundedElastic());
        if (!ID.matcher(id).matches()) {
            return html.flatMap(SharedBuildPreview::page);
        }
        Mono<Map<String, Object>> build = keylabApi.get()
            .uri("/v1/builds/{id}", id)
            .accept(MediaType.APPLICATION_JSON)
            .retrieve()
            .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() { })
            .timeout(LOOKUP_TIMEOUT)
            .onErrorResume((error) -> Mono.empty());
        return html.flatMap((plain) -> build
            .map((found) -> withPreview(plain, found, appUrl, id))
            .defaultIfEmpty(plain))
            .flatMap(SharedBuildPreview::page);
    }

    private String readIndex() {
        try {
            return index.getContentAsString(StandardCharsets.UTF_8);
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** {@code no-cache}: a build that goes private or is deleted loses its preview at once. */
    private static Mono<ServerResponse> page(String html) {
        return ServerResponse.ok()
            .contentType(MediaType.TEXT_HTML)
            .cacheControl(CacheControl.noCache())
            .bodyValue(html);
    }

    /**
     * The index page with the build's link preview: its name as the title,
     * the share image, and Open Graph and Twitter card tags. A build that is
     * not public, or has no name, leaves the page as it is.
     */
    static String withPreview(String index, Map<String, Object> build, String appUrl, String id) {
        if (!"public".equals(build.get("visibility")) || !(build.get("name") instanceof String name) || name.isBlank()) {
            return index;
        }
        String title = escape(name.strip()) + " · KeyLab";
        String url = appUrl + "/keylab/b/" + id;
        String image = appUrl + "/bff/keylab/v1/builds/" + id + "/share-image";
        String tags = String.join("\n    ",
                "<meta name=\"description\" content=\"" + DESCRIPTION + "\" />",
                "<meta property=\"og:type\" content=\"website\" />",
                "<meta property=\"og:site_name\" content=\"KeyLab\" />",
                "<meta property=\"og:title\" content=\"" + escape(name.strip()) + "\" />",
                "<meta property=\"og:description\" content=\"" + DESCRIPTION + "\" />",
                "<meta property=\"og:url\" content=\"" + url + "\" />",
                "<meta property=\"og:image\" content=\"" + image + "\" />",
                "<meta name=\"twitter:card\" content=\"summary_large_image\" />",
                "<meta name=\"twitter:title\" content=\"" + escape(name.strip()) + "\" />",
                "<meta name=\"twitter:image\" content=\"" + image + "\" />");
        String html = index.replaceFirst("(?s)<title>.*?</title>", "<title>" + Matcher.quoteReplacement(title) + "</title>");
        int head = html.indexOf("</head>");
        if (head < 0) {
            return index;
        }
        return html.substring(0, head) + "  " + tags + "\n  " + html.substring(head);
    }

    /** Text for an HTML attribute or element: the five characters that could end it. */
    static String escape(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
