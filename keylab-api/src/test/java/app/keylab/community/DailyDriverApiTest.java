package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;

/** US-26: ME-02 pins a daily driver and sets the public tabs; ME-01 shows both right after. */
class DailyDriverApiTest extends CommunityTest {

    @Test
    void aMemberPinsOneOfTheirPublicBuildsAndMeShowsItAtOnce() throws Exception {
        Member member = newMember("Pin Ner");
        UUID build = saveBuild(member, "Night Thock 65", "public");
        String username = username(member);

        patchProfile(member, "{ \"dailyDriverBuildId\": \"" + build + "\" }")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dailyDriver.id").value(build.toString()))
            .andExpect(jsonPath("$.dailyDriver.name").value("Night Thock 65"))
            .andExpect(jsonPath("$.dailyDriver.owner.username").value(username))
            .andExpect(jsonPath("$.dailyDriver.switch.slug").value(switchSlug()))
            .andExpect(jsonPath("$.dailyDriver.mods.length()").value(2));
        assertThat(me(member).at("/dailyDriver/id").asString()).isEqualTo(build.toString());

        // null unpins.
        patchProfile(member, "{ \"dailyDriverBuildId\": null }")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dailyDriver").isEmpty());
    }

    @Test
    void onlyMyPublicBuildsCanBePinned() throws Exception {
        Member member = newMember("Only Mine");
        Member other = newMember("Some One");
        UUID mine = saveBuild(member, "Quiet 75", "private");
        UUID theirs = saveBuild(other, "Their Board", "public");

        for (UUID build : new UUID[] { mine, theirs, UUID.randomUUID() }) {
            patchProfile(member, "{ \"dailyDriverBuildId\": \"" + build + "\" }")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].pointer").value("/dailyDriverBuildId"))
                .andExpect(jsonPath("$.errors[0].code").value("build_not_pinnable"));
        }
        patchProfile(member, "{ \"dailyDriverBuildId\": \"night-thock\" }")
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].code").value("type"));
        assertThat(me(member).get("dailyDriver").isNull()).isTrue();
    }

    @Test
    void aPinnedBuildThatGoesPrivateIsUnpinned() throws Exception {
        Member member = newMember("Goes Private");
        UUID build = saveBuild(member, "Coral Pop 60", "public");
        patchProfile(member, "{ \"dailyDriverBuildId\": \"" + build + "\" }").andExpect(status().isOk());

        String buildTag = mvc.perform(bearer(get("/v1/builds/" + build), member.token())).andReturn().getResponse()
            .getHeader("ETag");
        mvc.perform(bearer(patch("/v1/builds/" + build), member.token()).contentType(MERGE_PATCH)
                .header("If-Match", buildTag).content("{ \"visibility\": \"private\" }"))
            .andExpect(status().isOk());

        // Shown as none at once; the listener clears the pin itself soon after.
        assertThat(me(member).get("dailyDriver").isNull()).isTrue();
        await(() -> jdbc.sql("SELECT daily_driver_build_id IS NULL FROM community.profiles WHERE user_id = ?")
            .param(member.id()).query(Boolean.class).single());
    }

    @Test
    void publicTabsAreSetOneByOneAndMeListsThemAll() throws Exception {
        Member member = newMember("Tab Setter");
        assertThat(me(member).get("publicTabs").toString())
            .isEqualTo("{\"builds\":true,\"liked\":true,\"collections\":true,\"activity\":true}");

        patchProfile(member, "{ \"publicTabs\": { \"liked\": false, \"activity\": false } }")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.publicTabs.builds").value(true))
            .andExpect(jsonPath("$.publicTabs.liked").value(false))
            .andExpect(jsonPath("$.publicTabs.collections").value(true))
            .andExpect(jsonPath("$.publicTabs.activity").value(false));

        patchProfile(member, "{ \"publicTabs\": { \"likes\": true, \"builds\": \"yes\" } }")
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors.length()").value(2));
        patchProfile(member, "{ \"publicTabs\": null }")
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].pointer").value("/publicTabs"));
    }
}
