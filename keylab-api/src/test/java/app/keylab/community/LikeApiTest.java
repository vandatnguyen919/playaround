package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** US-21: SOC-09 like and unlike, SOC-03 the Liked tab. */
class LikeApiTest extends CommunityTest {

    @Test
    void likingIsIdempotentAndCountsOnTheCard() throws Exception {
        Member author = newMember("Liked Author");
        Member fan = newMember("Heart Giver");
        String authorName = username(author);
        UUID build = saveBuild(author, "Lovely Thock", "public");

        for (int i = 0; i < 2; i++) {
            mvc.perform(bearer(put("/v1/me/likes/" + build), fan.token())).andExpect(status().isNoContent());
        }
        JsonNode list = body(mvc.perform(bearer(get("/v1/users/" + authorName + "/builds"), fan.token())));
        assertThat(list.get("data").get(0).get("likeCount").asInt()).isEqualTo(1);
        assertThat(list.get("data").get(0).get("liked").asBoolean()).isTrue();
        // A guest sees the count but no liked flag.
        JsonNode guest = body(mvc.perform(get("/v1/users/" + authorName + "/builds")));
        assertThat(guest.get("data").get(0).has("liked")).isFalse();

        for (int i = 0; i < 2; i++) {
            mvc.perform(bearer(delete("/v1/me/likes/" + build), fan.token())).andExpect(status().isNoContent());
        }
        assertThat(body(mvc.perform(get("/v1/users/" + authorName + "/builds"))).get("data").get(0).get("likeCount")
            .asInt()).isZero();
    }

    @Test
    void privateUnknownAndGuestLikesAreRefused() throws Exception {
        Member author = newMember("Secretive Author");
        Member fan = newMember("Nosy Fan");
        UUID hidden = saveBuild(author, "Under Wraps", "private");
        mvc.perform(bearer(put("/v1/me/likes/" + hidden), fan.token()))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("build_not_found"));
        mvc.perform(bearer(put("/v1/me/likes/" + UUID.randomUUID()), fan.token()))
            .andExpect(status().isNotFound());
        mvc.perform(put("/v1/me/likes/" + hidden)).andExpect(status().isUnauthorized());
    }

    @Test
    void likedTabListsBuildsWithAuthorsNewestFirst() throws Exception {
        Member a = newMember("First Maker");
        Member b = newMember("Second Maker");
        Member fan = newMember("Collector Fan");
        username(a);
        username(b);
        String fanName = username(fan);
        UUID older = saveBuild(a, "Liked First", "public");
        UUID newer = saveBuild(b, "Liked Second", "public");
        mvc.perform(bearer(put("/v1/me/likes/" + older), fan.token())).andExpect(status().isNoContent());
        mvc.perform(bearer(put("/v1/me/likes/" + newer), fan.token())).andExpect(status().isNoContent());

        JsonNode first = body(mvc.perform(get("/v1/users/" + fanName + "/likes?page_size=1")).andExpect(status().isOk()));
        assertThat(first.get("data").get(0).get("id").asString()).isEqualTo(newer.toString());
        assertThat(first.get("data").get(0).get("owner").get("username").asString()).isEqualTo(username(b));
        String token = first.get("page").get("nextPageToken").asString();
        JsonNode second = body(mvc.perform(get("/v1/users/" + fanName + "/likes?page_size=1&page_token=" + token)));
        assertThat(second.get("data").get(0).get("id").asString()).isEqualTo(older.toString());

        // The liked build shows on the fan's timeline.
        JsonNode activity = body(mvc.perform(get("/v1/users/" + fanName + "/activity")));
        assertThat(activity.get("data").get(0).get("kind").asString()).isEqualTo("liked");

        patchProfile(fan, "{\"publicTabs\":{\"liked\":false}}").andExpect(status().isOk());
        mvc.perform(get("/v1/users/" + fanName + "/likes"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("tab_private"));
    }
}
