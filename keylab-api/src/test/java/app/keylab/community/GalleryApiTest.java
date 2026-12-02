package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** US-20: SOC-11, the community gallery with its authors. */
class GalleryApiTest extends CommunityTest {

    @Test
    void featuredKeepsSlotOrderAndEachBuildHasItsAuthor() throws Exception {
        Member a = newMember("Featured One");
        Member b = newMember("Featured Two");
        username(a);
        username(b);
        UUID first = saveBuild(b, "Slot One", "public");
        UUID second = saveBuild(a, "Slot Two", "public");
        UUID gone = saveBuild(a, "Went Private", "private");
        jdbc.sql("DELETE FROM moderation.featured_slots").update();
        jdbc.sql("INSERT INTO moderation.featured_slots (slot, build_id) VALUES (1, ?), (2, ?), (3, ?)")
            .params(first, gone, second).update();

        JsonNode page = body(mvc.perform(get("/v1/community/builds")).andExpect(status().isOk()));
        assertThat(ids(page)).containsExactly(first.toString(), second.toString());
        assertThat(page.get("data").get(0).get("owner").get("username").asString()).isEqualTo(username(b));
        assertThat(page.get("page").get("nextPageToken").isNull()).isTrue();
        jdbc.sql("DELETE FROM moderation.featured_slots").update();
    }

    @Test
    void newAndPopularLeaveOutHiddenAndSuspendedAuthors() throws Exception {
        Member shown = newMember("Gallery Regular");
        Member quiet = newMember("Gallery Private");
        Member banned = newMember("Gallery Suspended");
        for (Member m : List.of(shown, quiet, banned)) {
            username(m); // makes the profile, so the builds have an author
        }
        UUID older = saveBuild(shown, "Older Public", "public");
        UUID newer = saveBuild(shown, "Newer Public", "public");
        UUID secret = saveBuild(quiet, "Private Author", "public");
        UUID barred = saveBuild(banned, "Suspended Author", "public");
        jdbc.sql("UPDATE community.profiles SET private = true WHERE user_id = ?").param(quiet.id()).update();
        jdbc.sql("INSERT INTO backoffice.suspended_users (user_id) VALUES (?)").param(banned.id()).update();
        jdbc.sql("UPDATE builds.builds SET like_count = 100000 WHERE id = ?").param(older).update();

        List<String> fresh = ids(body(mvc.perform(get("/v1/community/builds?filter=new&page_size=100"))));
        assertThat(fresh).contains(newer.toString(), older.toString())
            .doesNotContain(secret.toString(), barred.toString());
        assertThat(fresh.indexOf(newer.toString())).isLessThan(fresh.indexOf(older.toString()));

        JsonNode popular = body(mvc.perform(get("/v1/community/builds?filter=popular&page_size=1")));
        assertThat(ids(popular)).containsExactly(older.toString());
        String token = popular.get("page").get("nextPageToken").asString();
        assertThat(ids(body(mvc.perform(get("/v1/community/builds?filter=popular&page_size=100&page_token=" + token)))))
            .doesNotContain(older.toString(), secret.toString(), barred.toString());

        mvc.perform(get("/v1/community/builds?filter=new&page_token=" + token))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("invalid_page_token"));
        mvc.perform(get("/v1/community/builds?filter=trending"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("invalid_filter"));
        jdbc.sql("UPDATE builds.builds SET like_count = 0 WHERE id = ?").param(older).update();
    }

    private static List<String> ids(JsonNode page) {
        List<String> out = new ArrayList<>();
        page.get("data").forEach((b) -> out.add(b.get("id").asString()));
        return out;
    }
}
