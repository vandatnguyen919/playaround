package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** US-17: SOC-01, SOC-02, SOC-04, SOC-05 and SOC-06 as visitors and guests see them. */
class PublicProfileApiTest extends CommunityTest {

    @Test
    void visitorsSeeOnlyPublicBuildsAndCollections() throws Exception {
        Member owner = newMember("Tactile First");
        String name = username(owner);
        UUID shown = saveBuild(owner, "Coral TKL", "public");
        UUID hidden = saveBuild(owner, "Secret 60", "private");
        UUID open = collection(owner, "Bumps I love", "public", shown);
        UUID closed = collection(owner, "Wishlist", "private", hidden);

        // A guest: the profile, its public build, its public collection.
        JsonNode profile = body(mvc.perform(get("/v1/users/" + name)).andExpect(status().isOk()));
        assertThat(profile.get("restricted").asBoolean()).isFalse();
        assertThat(profile.get("stats").get("builds").asInt()).isEqualTo(1);
        assertThat(profile.has("email")).isFalse();
        JsonNode builds = body(mvc.perform(get("/v1/users/" + name + "/builds")).andExpect(status().isOk()));
        assertThat(builds.get("data")).extracting((b) -> b.get("id").asString()).containsExactly(shown.toString());
        assertThat(builds.get("data").get(0).get("owner").get("username").asString()).isEqualTo(name);
        JsonNode cols = body(mvc.perform(get("/v1/users/" + name + "/collections")).andExpect(status().isOk()));
        assertThat(cols.get("data")).extracting((c) -> c.get("id").asString()).containsExactly(open.toString());
        assertThat(cols.get("data").get(0).get("items").get(0).get("build").get("name").asString())
            .isEqualTo("Coral TKL");
        mvc.perform(get("/v1/collections/" + open)).andExpect(status().isOk());
        mvc.perform(get("/v1/collections/" + closed)).andExpect(status().isNotFound());

        // The owner sees everything.
        JsonNode mine = body(mvc.perform(bearer(get("/v1/users/" + name + "/builds"), owner.token())));
        assertThat(mine.get("data")).hasSize(2);
        JsonNode myCols = body(mvc.perform(bearer(get("/v1/users/" + name + "/collections"), owner.token())));
        assertThat(myCols.get("data")).hasSize(2);
        mvc.perform(bearer(get("/v1/collections/" + closed), owner.token())).andExpect(status().isOk());
    }

    @Test
    void aPrivateProfileIsRestrictedAndAnUnknownOneIsNotFound() throws Exception {
        Member owner = newMember("Quiet Person");
        String name = username(owner);
        saveBuild(owner, "Hush 65", "public");
        jdbc.sql("UPDATE community.profiles SET private = true WHERE user_id = ?").param(owner.id()).update();

        Member visitor = newMember("Curious Visitor");
        JsonNode profile = body(mvc.perform(bearer(get("/v1/users/" + name), visitor.token()))
            .andExpect(status().isOk()));
        assertThat(profile.get("restricted").asBoolean()).isTrue();
        assertThat(profile.get("displayName").asString()).isEqualTo("Quiet Person");
        assertThat(profile.has("stats")).isFalse();
        assertThat(profile.has("dailyDriver")).isFalse();
        mvc.perform(bearer(get("/v1/users/" + name + "/builds"), visitor.token()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("profile_private"));

        // The owner is never restricted.
        JsonNode own = body(mvc.perform(bearer(get("/v1/users/" + name), owner.token())));
        assertThat(own.get("restricted").asBoolean()).isFalse();

        mvc.perform(get("/v1/users/nobody.here.at.all")).andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("user_not_found"));
    }

    @Test
    void activityShowsPublishedBuildsAndHidesWhenTheOwnerTurnsItOff() throws Exception {
        Member owner = newMember("Active One");
        String name = username(owner);
        UUID build = saveBuild(owner, "Night Thock", "public");
        saveBuild(owner, "Not Shown", "private");

        await(() -> {
            try {
                return body(mvc.perform(get("/v1/users/" + name + "/activity"))).get("data").size() == 1;
            }
            catch (Exception ex) {
                return false;
            }
        });
        JsonNode feed = body(mvc.perform(get("/v1/users/" + name + "/activity")).andExpect(status().isOk()));
        JsonNode item = feed.get("data").get(0);
        assertThat(item.get("kind").asString()).isEqualTo("published");
        assertThat(item.get("target").get("label").asString()).isEqualTo("Night Thock");
        assertThat(item.get("target").get("href").asString()).isEqualTo("/keylab/b/" + build);

        patchProfile(owner, "{ \"publicTabs\": { \"activity\": false } }").andExpect(status().isOk());
        mvc.perform(get("/v1/users/" + name + "/activity")).andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("tab_private"));
        mvc.perform(bearer(get("/v1/users/" + name + "/activity"), owner.token())).andExpect(status().isOk());
        JsonNode profile = body(mvc.perform(get("/v1/users/" + name)));
        assertThat(profile.get("publicTabs").get("activity").asBoolean()).isFalse();
    }

    /** A collection written straight to its tables: SOC-10 arrives with US-22. */
    UUID collection(Member owner, String name, String visibility, UUID build) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO community.collections (id, owner_id, name, visibility) VALUES (?, ?, ?, ?)")
            .params(id, owner.id(), name, visibility).update();
        jdbc.sql("INSERT INTO community.collection_items (id, collection_id, build_id) VALUES (?, ?, ?)")
            .params(UUID.randomUUID(), id, build).update();
        return id;
    }
}
