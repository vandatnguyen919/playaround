package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import tools.jackson.databind.JsonNode;

/** US-23: SOC-12 reports, SOC-13 blocks. */
class BlockReportApiTest extends CommunityTest {

    @Test
    void aBlockedMemberGets404AndCannotFollow() throws Exception {
        Member me = newMember("Blocker Person");
        Member pest = newMember("Pesky Person");
        String myName = username(me);
        String pestName = username(pest);
        mvc.perform(bearer(put("/v1/me/following/" + myName), pest.token())).andExpect(status().isOk());

        for (int i = 0; i < 2; i++) {
            mvc.perform(bearer(put("/v1/me/blocks/" + pestName), me.token())).andExpect(status().isNoContent());
        }
        mvc.perform(bearer(get("/v1/users/" + myName), pest.token()))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("user_not_found"));
        mvc.perform(bearer(get("/v1/users/" + myName + "/builds"), pest.token())).andExpect(status().isNotFound());
        mvc.perform(bearer(put("/v1/me/following/" + myName), pest.token())).andExpect(status().isNotFound());
        // Blocking ended their follow; others still see the profile.
        assertThat(body(mvc.perform(get("/v1/users/" + myName))).get("stats").get("followers").asInt()).isZero();
        assertThat(body(mvc.perform(bearer(get("/v1/users/" + pestName), me.token()))).get("blocked").asBoolean())
            .isTrue();

        JsonNode list = body(mvc.perform(bearer(get("/v1/me/blocks"), me.token())).andExpect(status().isOk()));
        assertThat(list.get("data")).extracting((u) -> u.get("username").asString()).containsExactly(pestName);

        mvc.perform(bearer(put("/v1/me/blocks/" + myName), me.token()))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("cannot_block_self"));

        mvc.perform(bearer(delete("/v1/me/blocks/" + pestName), me.token())).andExpect(status().isNoContent());
        mvc.perform(bearer(get("/v1/users/" + myName), pest.token())).andExpect(status().isOk());
        assertThat(body(mvc.perform(bearer(get("/v1/me/blocks"), me.token()))).get("data")).isEmpty();
    }

    @Test
    void reportsLandInTheModerationQueueOnce() throws Exception {
        Member reporter = newMember("Careful Reporter");
        Member author = newMember("Reported Author");
        String authorName = username(author);
        UUID build = saveBuild(author, "Questionable", "public");
        UUID hidden = saveBuild(author, "Hidden One", "private");

        for (int i = 0; i < 2; i++) {
            mvc.perform(bearer(post("/v1/reports"), reporter.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetType\":\"profile\",\"targetId\":\"" + authorName + "\",\"reason\":\"spam\"}"))
                .andExpect(status().isAccepted());
        }
        mvc.perform(bearer(post("/v1/reports"), reporter.token()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"targetType\":\"build\",\"targetId\":\"" + build + "\",\"reason\":\"offensive\",\"note\":\" rude name \"}"))
            .andExpect(status().isAccepted());
        assertThat(jdbc.sql("SELECT count(*) FROM moderation.reports WHERE reporter_id = ? AND target_type = 'profile'")
            .param(reporter.id()).query(Integer.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT note FROM moderation.reports WHERE reporter_id = ? AND target_id = ?")
            .params(reporter.id(), build).query(String.class).single()).isEqualTo("rude name");

        mvc.perform(bearer(post("/v1/reports"), reporter.token()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"targetType\":\"build\",\"targetId\":\"" + hidden + "\",\"reason\":\"spam\"}"))
            .andExpect(status().isNotFound());
        mvc.perform(bearer(post("/v1/reports"), reporter.token()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"targetType\":\"profile\",\"targetId\":\"" + authorName + "\",\"reason\":\"meh\"}"))
            .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.errors[0].pointer").value("/reason"));
        mvc.perform(bearer(post("/v1/reports"), reporter.token()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"targetType\":\"profile\",\"targetId\":\"" + username(reporter) + "\",\"reason\":\"spam\"}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("cannot_report_self"));
        mvc.perform(post("/v1/reports").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
    }
}
