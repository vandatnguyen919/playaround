package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/**
 * US-15: BLD-06 copies someone's public build. It lives with the community
 * tests because the copy is offered from a public profile, and these
 * fixtures make members and builds.
 */
class CopyBuildApiTest extends CommunityTest {

    @Test
    void aCopyIsPrivateCreditedAndOwnedByTheCopier() throws Exception {
        Member author = newMember("Original Maker");
        Member remixer = newMember("Remixer");
        UUID source = saveBuild(author, "Cream Thock", "public");
        String key = UUID.randomUUID().toString();

        JsonNode copy = null;
        for (int i = 0; i < 2; i++) {
            copy = body(mvc.perform(bearer(post("/v1/builds/" + source + "/copies"), remixer.token())
                .header("Idempotency-Key", key))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().exists("ETag")));
        }
        assertThat(copy.get("visibility").asString()).isEqualTo("private");
        assertThat(copy.get("name").asString()).isEqualTo("Cream Thock");
        assertThat(copy.get("copiedFrom").get("buildId").asString()).isEqualTo(source.toString());
        assertThat(copy.get("version").asLong()).isEqualTo(1);

        JsonNode mine = body(mvc.perform(bearer(get("/v1/me/builds"), remixer.token())));
        assertThat(mine.get("data")).hasSize(1);
        assertThat(mine.get("data").get(0).get("id").asString()).isEqualTo(copy.get("id").asString());
        // The copy has the source's parts.
        JsonNode original = body(mvc.perform(get("/v1/builds/" + source)));
        assertThat(copy.get("switch")).isEqualTo(original.get("switch"));
    }

    @Test
    void onlyPublicBuildsCanBeCopied() throws Exception {
        Member author = newMember("Private Maker");
        Member remixer = newMember("Would Be Remixer");
        UUID hidden = saveBuild(author, "Not For You", "private");
        mvc.perform(bearer(post("/v1/builds/" + hidden + "/copies"), remixer.token())).andExpect(status().isNotFound());
        mvc.perform(bearer(post("/v1/builds/" + UUID.randomUUID() + "/copies"), remixer.token()))
            .andExpect(status().isNotFound());
        mvc.perform(bearer(post("/v1/builds/nonsense/copies"), remixer.token())).andExpect(status().isNotFound());
        mvc.perform(post("/v1/builds/" + hidden + "/copies")).andExpect(status().isUnauthorized());
    }
}
