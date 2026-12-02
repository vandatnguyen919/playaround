package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** US-18: SOC-07 follow and unfollow, SOC-08 followers and following. */
class FollowApiTest extends CommunityTest {

    @Test
    void followAndUnfollowAreIdempotentAndCount() throws Exception {
        Member fan = newMember("Big Fan");
        Member star = newMember("Thock Star");
        String starName = username(star);

        for (int i = 0; i < 2; i++) {
            mvc.perform(bearer(put("/v1/me/following/" + starName), fan.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("following"));
        }
        JsonNode seen = body(mvc.perform(bearer(get("/v1/users/" + starName), fan.token())));
        assertThat(seen.get("following").asBoolean()).isTrue();
        assertThat(seen.get("followStatus").asString()).isEqualTo("following");
        assertThat(seen.get("stats").get("followers").asInt()).isEqualTo(1);
        // The star sees the fan follows them.
        JsonNode back = body(mvc.perform(bearer(get("/v1/users/" + username(fan)), star.token())));
        assertThat(back.get("followsYou").asBoolean()).isTrue();
        assertThat(me(fan).get("stats").get("following").asInt()).isEqualTo(1);

        for (int i = 0; i < 2; i++) {
            mvc.perform(bearer(delete("/v1/me/following/" + starName), fan.token())).andExpect(status().isNoContent());
        }
        assertThat(body(mvc.perform(get("/v1/users/" + starName))).get("stats").get("followers").asInt()).isZero();

        mvc.perform(bearer(put("/v1/me/following/" + username(fan)), fan.token()))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("cannot_follow_self"));
        mvc.perform(bearer(put("/v1/me/following/no.one.by.that"), fan.token()))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("user_not_found"));
    }

    @Test
    void aPrivateProfileGetsARequestThatOpensItOnceApproved() throws Exception {
        Member fan = newMember("Hopeful Fan");
        Member quiet = newMember("Private Star");
        String name = username(quiet);
        jdbc.sql("UPDATE community.profiles SET private = true WHERE user_id = ?").param(quiet.id()).update();

        mvc.perform(bearer(put("/v1/me/following/" + name), fan.token()))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("requested"));
        JsonNode seen = body(mvc.perform(bearer(get("/v1/users/" + name), fan.token())));
        assertThat(seen.get("restricted").asBoolean()).isTrue();
        assertThat(seen.get("followStatus").asString()).isEqualTo("requested");

        // Approved (the approval screen comes with Settings): the profile opens.
        jdbc.sql("UPDATE community.follows SET status = 'active' WHERE follower_id = ?").param(fan.id()).update();
        assertThat(body(mvc.perform(bearer(get("/v1/users/" + name), fan.token()))).get("restricted").asBoolean())
            .isFalse();
        mvc.perform(bearer(get("/v1/users/" + name + "/builds"), fan.token())).andExpect(status().isOk());
    }

    @Test
    void followersAndFollowingPageByCursor() throws Exception {
        Member star = newMember("Popular One");
        String name = username(star);
        for (int i = 0; i < 3; i++) {
            Member fan = newMember("Fan " + i);
            mvc.perform(bearer(put("/v1/me/following/" + name), fan.token())).andExpect(status().isOk());
        }
        JsonNode first = body(mvc.perform(get("/v1/users/" + name + "/followers?page_size=2")).andExpect(status().isOk()));
        assertThat(first.get("data")).hasSize(2);
        String token = first.get("page").get("nextPageToken").asString();
        JsonNode second = body(mvc.perform(get("/v1/users/" + name + "/followers?page_size=2&page_token=" + token)));
        assertThat(second.get("data")).hasSize(1);
        assertThat(second.get("page").get("nextPageToken").isNull()).isTrue();
        assertThat(second.get("data").get(0).get("displayName").asString()).isEqualTo("Fan 0");

        String fanName = first.get("data").get(0).get("username").asString();
        JsonNode following = body(mvc.perform(get("/v1/users/" + fanName + "/following")));
        assertThat(following.get("data")).extracting((u) -> u.get("username").asString()).containsExactly(name);
    }
}
