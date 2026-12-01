package app.keylab.community;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import app.keylab.shared.security.Roles;
import app.keylab.testing.IntegrationTest;
import app.keylab.testing.StubJwks;
import app.keylab.testing.TestTokens;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** US-24: ME-01 (header fields), ME-02 name, username, bio, location and links, ME-03. */
class ProfileApiTest extends IntegrationTest {

    static final String ME = "/v1/me";
    static final String PROFILE = "/v1/me/profile";
    static final String MERGE_PATCH = "application/merge-patch+json";

    static String member(String keycloakUsername, String name) {
        return TestTokens.sign(StubJwks.KEY, StubJwks.claims(Roles.USER)
            .subject(UUID.randomUUID().toString())
            .claim("preferred_username", keycloakUsername)
            .claim("name", name)
            .build());
    }

    static String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    String eTag(String token) throws Exception {
        MvcResult result = mvc.perform(bearer(get(ME), token)).andExpect(status().isOk()).andReturn();
        return result.getResponse().getHeader("ETag");
    }

    @Test
    void theFirstReadStartsTheProfileFromKeycloak() throws Exception {
        String handle = unique("thock");
        String token = member(handle + "@example.com", "Thock Wise");
        mvc.perform(bearer(get(ME), token))
            .andExpect(status().isOk())
            .andExpect(header().string("ETag", "\"0\""))
            .andExpect(header().string("Cache-Control", Matchers.containsString("no-store")))
            .andExpect(jsonPath("$.username").value(handle))
            .andExpect(jsonPath("$.displayName").value("Thock Wise"))
            .andExpect(jsonPath("$.initials").value("TW"))
            .andExpect(jsonPath("$.avatarColor").value("#FFD24D"))
            .andExpect(jsonPath("$.plan").value("free"))
            .andExpect(jsonPath("$.restricted").value(false))
            .andExpect(jsonPath("$.roles[0]").value(Roles.USER))
            .andExpect(jsonPath("$.joinedAt").value(Matchers.notNullValue()));

        // Someone else with the same Keycloak username gets a number on the end.
        mvc.perform(bearer(get(ME), member(handle, "Other")))
            .andExpect(jsonPath("$.username").value(handle + "2"));
    }

    @Test
    void aMemberEditsEveryFieldAndTheETagMoves() throws Exception {
        String token = member(unique("edit"), "Edit Me");
        String tag = eTag(token);
        String username = unique("clack.");
        mvc.perform(bearer(patch(PROFILE), token).contentType(MERGE_PATCH).header("If-Match", tag)
                .content("""
                        { "displayName": "  Clack Attack ", "username": "%s",
                          "bio": "Linears, foam, no rattle.", "location": "Hanoi, Vietnam",
                          "links": { "website": "https://clack.example", "youtube": "clackattack",
                                     "instagram": "clack.attack", "discord": "clack_attack" } }
                        """.formatted(username)))
            .andExpect(status().isOk())
            .andExpect(header().string("ETag", "\"1\""))
            .andExpect(jsonPath("$.displayName").value("Clack Attack"))
            .andExpect(jsonPath("$.username").value(username))
            .andExpect(jsonPath("$.bio").value("Linears, foam, no rattle."))
            .andExpect(jsonPath("$.location").value("Hanoi, Vietnam"))
            .andExpect(jsonPath("$.links.website").value("https://clack.example"))
            .andExpect(jsonPath("$.links.discord").value("clack_attack"));

        // Merge Patch: null removes, a missing field stays.
        mvc.perform(bearer(patch(PROFILE), token).contentType(MERGE_PATCH).header("If-Match", "\"1\"")
                .content("{ \"bio\": null, \"links\": { \"website\": null } }"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.bio").value(""))
            .andExpect(jsonPath("$.links.website").doesNotExist())
            .andExpect(jsonPath("$.links.youtube").value("clackattack"))
            .andExpect(jsonPath("$.username").value(username));
        mvc.perform(bearer(get(ME), token)).andExpect(jsonPath("$.bio").value(""));
    }

    @Test
    void aTakenUsernameIs409AndAFreeOneIsAvailable() throws Exception {
        String taken = unique("taken");
        String owner = member(taken, "Owner");
        eTag(owner);
        String token = member(unique("rival"), "Rival");

        mvc.perform(bearer(patch(PROFILE), token).contentType(MERGE_PATCH).header("If-Match", eTag(token))
                .content("{ \"username\": \"" + taken + "\" }"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("username_taken"))
            .andExpect(jsonPath("$.errors[0].pointer").value("/username"))
            .andExpect(jsonPath("$.errors[0].message").value("@" + taken + " is taken. Try another."));

        mvc.perform(bearer(get("/v1/usernames/{username}/availability", taken), token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available").value(false))
            .andExpect(jsonPath("$.reason").value("taken"));
        // The owner's own username is free for them.
        mvc.perform(bearer(get("/v1/usernames/{username}/availability", taken), owner))
            .andExpect(jsonPath("$.available").value(true));
        mvc.perform(bearer(get("/v1/usernames/{username}/availability", unique("free")), token))
            .andExpect(jsonPath("$.available").value(true))
            .andExpect(jsonPath("$.reason").doesNotExist());
        mvc.perform(bearer(get("/v1/usernames/{username}/availability", "admin"), token))
            .andExpect(jsonPath("$.reason").value("reserved"));
        mvc.perform(bearer(get("/v1/usernames/{username}/availability", "No Spaces"), token))
            .andExpect(jsonPath("$.reason").value("invalid"));
    }

    @Test
    void eachBadFieldIsNamedInOne422() throws Exception {
        String token = member(unique("bad"), "Bad Fields");
        String tag = eTag(token);
        mvc.perform(bearer(patch(PROFILE), token).contentType(MERGE_PATCH).header("If-Match", tag)
                .content("""
                        { "displayName": "%s", "username": "No", "bio": "%s",
                          "links": { "website": "keylab.example", "youtube": "@me", "instagram": "a b",
                                     "discord": "D" } }
                        """.formatted("x".repeat(41), "b".repeat(161))))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.code").value("validation_failed"))
            .andExpect(jsonPath("$.errors[*].pointer", Matchers.containsInAnyOrder("/displayName", "/username",
                    "/bio", "/links/website", "/links/youtube", "/links/instagram", "/links/discord")))
            .andExpect(jsonPath("$.errors[?(@.pointer == '/links/website')].code").value("invalid_url"));

        mvc.perform(bearer(patch(PROFILE), token).contentType(MERGE_PATCH).header("If-Match", tag)
                .content("{ \"displayName\": \"   \", \"username\": \"admin\", \"theme\": \"ink\" }"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[*].pointer", Matchers.contains("/theme")));
        mvc.perform(bearer(patch(PROFILE), token).contentType(MERGE_PATCH).header("If-Match", tag)
                .content("{ \"displayName\": \"   \", \"username\": \"admin\" }"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[*].code", Matchers.containsInAnyOrder("required", "username_reserved")));

        // Nothing was saved.
        mvc.perform(bearer(get(ME), token)).andExpect(header().string("ETag", tag));
    }

    @Test
    void aChangeNeedsTheCurrentETag() throws Exception {
        String token = member(unique("tag"), "Tag Check");
        eTag(token);
        mvc.perform(bearer(patch(PROFILE), token).contentType(MERGE_PATCH).content("{ \"bio\": \"hi\" }"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("if_match_required"));
        mvc.perform(bearer(patch(PROFILE), token).contentType(MERGE_PATCH).header("If-Match", "\"7\"")
                .content("{ \"bio\": \"hi\" }"))
            .andExpect(status().isPreconditionFailed());
    }

    @Test
    void guestsAreAskedToSignIn() throws Exception {
        mvc.perform(get(ME)).andExpect(status().isUnauthorized());
        mvc.perform(patch(PROFILE).contentType(MERGE_PATCH).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/usernames/{username}/availability", "anyone")).andExpect(status().isUnauthorized());
    }
}
