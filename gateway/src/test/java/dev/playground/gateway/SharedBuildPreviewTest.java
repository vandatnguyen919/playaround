package dev.playground.gateway;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.HttpMessageWriter;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.reactive.result.view.ViewResolver;

import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.web.reactive.function.server.RequestPredicates.GET;

/** US-09: a shared build's link preview, written into index.html by the gateway. */
class SharedBuildPreviewTest {

    private static final String ID = "0b6f8d5e-3c1a-4f7e-9a2b-5d4c3b2a1f00";

    private static final String APP = "https://app.example.com";

    private static final String INDEX = """
            <!doctype html>
            <html lang="en">
              <head>
                <meta charset="UTF-8" />
                <title>authn-authz-playground</title>
              </head>
              <body><div id="root"></div></body>
            </html>
            """;

    private final List<URI> asked = new ArrayList<>();

    private static Map<String, Object> build(String visibility, String name) {
        return Map.of("id", ID, "name", name, "visibility", visibility, "layout", "65");
    }

    @Test
    void aPublicBuildGetsItsNameAndShareImage() {
        String html = SharedBuildPreview.withPreview(INDEX, build("public", "Night Thock 65"), APP, ID);

        assertThat(html).contains("<title>Night Thock 65 · KeyLab</title>")
            .doesNotContain("authn-authz-playground")
            .contains("<meta property=\"og:title\" content=\"Night Thock 65\" />")
            .contains("<meta property=\"og:image\" content=\"" + APP + "/bff/keylab/v1/builds/" + ID + "/share-image\" />")
            .contains("<meta name=\"twitter:image\" content=\"" + APP + "/bff/keylab/v1/builds/" + ID + "/share-image\" />")
            .contains("<meta name=\"twitter:card\" content=\"summary_large_image\" />")
            .contains("<meta property=\"og:url\" content=\"" + APP + "/keylab/b/" + ID + "\" />");
        // The tags sit in the head, before it closes.
        assertThat(html.indexOf("og:image")).isLessThan(html.indexOf("</head>"));
    }

    @Test
    void aNameCannotBreakOutOfTheTags() {
        String html = SharedBuildPreview.withPreview(INDEX, build("public", "\"/><script>alert(1)</script> & $1"), APP, ID);

        assertThat(html).doesNotContain("<script>")
            .contains("content=\"&quot;/&gt;&lt;script&gt;alert(1)&lt;/script&gt; &amp; $1\"")
            .contains("<title>&quot;/&gt;&lt;script&gt;alert(1)&lt;/script&gt; &amp; $1 · KeyLab</title>");
    }

    @Test
    void aBuildThatIsNotPublicLeavesThePageAsItIs() {
        assertThat(SharedBuildPreview.withPreview(INDEX, build("private", "Secret"), APP, ID)).isEqualTo(INDEX);
        assertThat(SharedBuildPreview.withPreview(INDEX, Map.of("visibility", "public"), APP, ID)).isEqualTo(INDEX);
    }

    @Test
    void theHandlerAsksKeylabApiAsAGuestAndServesThePreview() {
        String body = """
                {"id":"%s","name":"Night Thock 65","visibility":"public","layout":"65"}
                """.formatted(ID);
        ServerResponse response = serve("/keylab/b/" + ID, answering(HttpStatus.OK, body));

        assertThat(asked).hasSize(1);
        assertThat(asked.getFirst().getPath()).isEqualTo("/v1/builds/" + ID);
        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.headers().getCacheControl()).isEqualTo("no-cache");
        assertThat(rendered(response)).contains("og:image");
    }

    @Test
    void aPrivateOrUnknownBuildGetsThePlainPage() {
        String notFound = "{\"status\":404,\"code\":\"build_not_found\"}";
        ServerResponse response = serve("/keylab/b/" + ID, answering(HttpStatus.NOT_FOUND, notFound));

        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rendered(response)).isEqualTo(INDEX);
    }

    @Test
    void keylabApiDownStillServesThePage() {
        ServerResponse response = serve("/keylab/b/" + ID, (request) -> Mono.error(new IllegalStateException("refused")));

        assertThat(response.statusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rendered(response)).isEqualTo(INDEX);
    }

    @Test
    void anIdThatIsNotAUuidIsNotLookedUp() {
        ServerResponse response = serve("/keylab/b/..%2F..%2Fadmin", answering(HttpStatus.OK, "{}"));

        assertThat(asked).isEmpty();
        assertThat(rendered(response)).isEqualTo(INDEX);
    }

    // --- helpers ---------------------------------------------------------------------

    private ExchangeFunction answering(HttpStatus status, String json) {
        return (request) -> Mono.just(ClientResponse.create(status)
            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .body(json)
            .build());
    }

    private ServerResponse serve(String path, ExchangeFunction keylabApi) {
        ExchangeFunction recording = (request) -> {
            asked.add(request.url());
            return keylabApi.exchange(request);
        };
        WebClient client = WebClient.builder().baseUrl("http://keylab-api:8183").exchangeFunction(recording).build();
        SharedBuildPreview preview = new SharedBuildPreview(new ByteArrayResource(INDEX.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public boolean exists() {
                return true;
            }
        }, client, APP);
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.method(HttpMethod.GET, path));
        ServerRequest request = ServerRequest.create(exchange, HandlerStrategies.withDefaults().messageReaders());
        return RouterFunctions.route(GET("/keylab/b/{id}"), preview::handle)
            .route(request)
            .flatMap((handler) -> handler.handle(request))
            .block();
    }

    private static String rendered(ServerResponse response) {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/"));
        response.writeTo(exchange, new ServerResponse.Context() {
            @Override
            public List<HttpMessageWriter<?>> messageWriters() {
                return HandlerStrategies.withDefaults().messageWriters();
            }

            @Override
            public List<ViewResolver> viewResolvers() {
                return List.of();
            }
        }).block();
        return exchange.getResponse().getBodyAsString().block();
    }
}
