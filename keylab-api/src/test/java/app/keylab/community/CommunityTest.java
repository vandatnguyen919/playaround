package app.keylab.community;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.function.Supplier;

import app.keylab.shared.security.Roles;
import app.keylab.testing.IntegrationTest;
import app.keylab.testing.StubJwks;
import app.keylab.testing.TestTokens;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * What the community API tests share (KL3): members with a profile, a
 * published switch, saved builds, and waiting for an event listener.
 */
abstract class CommunityTest extends IntegrationTest {

    static final String ME = "/v1/me";
    static final String PROFILE = "/v1/me/profile";
    static final String MERGE_PATCH = "application/merge-patch+json";
    static final String EDITOR = StubJwks.token(Roles.USER, Roles.VIEWER, Roles.EDITOR);

    private static String switchSlug;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected JsonMapper json;

    /** A signed-in member. Read {@link #username} to make their profile. */
    record Member(UUID id, String token) {
    }

    static String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    static Member newMember(String name) {
        UUID id = UUID.randomUUID();
        String token = TestTokens.sign(StubJwks.KEY, StubJwks.claims(Roles.USER)
            .subject(id.toString())
            .claim("preferred_username", unique("m"))
            .claim("name", name)
            .build());
        return new Member(id, token);
    }

    /** Makes the member's profile on first use and returns their username. */
    String username(Member member) throws Exception {
        return me(member).get("username").asString();
    }

    JsonNode me(Member member) throws Exception {
        return body(mvc.perform(bearer(get(ME), member.token())).andExpect(status().isOk()));
    }

    String eTag(Member member) throws Exception {
        return mvc.perform(bearer(get(ME), member.token())).andReturn().getResponse().getHeader("ETag");
    }

    ResultActions patchProfile(Member member, String patch) throws Exception {
        return mvc.perform(bearer(patch(PROFILE), member.token()).contentType(MERGE_PATCH)
            .header("If-Match", eTag(member)).content(patch));
    }

    JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    /** Saves a build for the member and returns its id. */
    UUID saveBuild(Member member, String name, String visibility) throws Exception {
        MvcResult created = mvc.perform(bearer(post("/v1/builds"), member.token())
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .content("""
                        { "name": "%s", "visibility": "%s", "layout": "65",
                          "switch": { "slug": "%s", "variant": "lubed" },
                          "mods": [ { "slug": "lube", "level": "light" }, { "slug": "case-foam" } ],
                          "keycaps": { "set": "navy-sun" },
                          "case": { "material": "alu", "color": "#2B4677", "plate": "brass", "mount": "gasket" },
                          "deskPad": "sky" }
                        """.formatted(name, visibility, switchSlug())))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(json.readTree(created.getResponse().getContentAsString()).get("id").asString());
    }

    /** A published switch with its stock takes, made once for all community tests. */
    synchronized String switchSlug() throws Exception {
        if (switchSlug != null) {
            return switchSlug;
        }
        String name = "Community " + UUID.randomUUID().toString().substring(0, 8);
        MvcResult created = mvc.perform(bearer(post("/v1/admin/switches"), EDITOR)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"" + name + "\", \"brand\": \"Thock Works\", \"type\": \"linear\", "
                        + "\"profile\": \"deep\" }"))
            .andExpect(status().isCreated()).andReturn();
        JsonNode sw = json.readTree(created.getResponse().getContentAsString());
        UUID id = UUID.fromString(sw.get("id").asString());
        jdbc.sql("UPDATE catalog.switches SET sound_status = 'recorded' WHERE id = ?").param(id).update();
        mvc.perform(bearer(post("/v1/admin/switches/" + id + "/publication"), EDITOR)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk());
        for (String stroke : new String[] { "press", "release" }) {
            jdbc.sql("""
                    INSERT INTO catalog.switch_recordings (switch_id, variant, stroke, recording_id, url, duration_ms,
                      loudness_lufs, peaks, processed_at)
                    VALUES (?, 'stock', ?, ?, ?, 180, -14.5, '[0.1,0.8,0.3]', now())
                    """)
                .params(id, stroke, UUID.randomUUID(), "/bff/keylab/v1/assets/sounds/stock-" + stroke + ".wav")
                .update();
        }
        switchSlug = sw.get("slug").asString();
        return switchSlug;
    }

    /** Waits up to 10 s for an event listener's work to show. */
    static void await(Supplier<Boolean> condition) throws InterruptedException {
        long end = System.currentTimeMillis() + 10_000;
        while (!condition.get()) {
            if (System.currentTimeMillis() > end) {
                throw new AssertionError("Timed out waiting for an event listener");
            }
            Thread.sleep(50);
        }
    }
}
