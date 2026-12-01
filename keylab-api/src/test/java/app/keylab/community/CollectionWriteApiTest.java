package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import tools.jackson.databind.JsonNode;

/** US-22: SOC-10 writes collections; SOC-04 and SOC-05 show them. */
class CollectionWriteApiTest extends CommunityTest {

    @Test
    void createRenameShareAndDelete() throws Exception {
        Member owner = newMember("Collector");
        String name = username(owner);
        String key = UUID.randomUUID().toString();
        JsonNode made = null;
        for (int i = 0; i < 2; i++) {
            made = body(mvc.perform(bearer(post("/v1/me/collections"), owner.token())
                .contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", key)
                .content("{\"name\":\"  Office quiet \"}"))
                .andExpect(status().isCreated()).andExpect(header().exists("Location")));
        }
        String id = made.get("id").asString();
        assertThat(made.get("name").asString()).isEqualTo("Office quiet");
        assertThat(made.get("visibility").asString()).isEqualTo("private");
        assertThat(body(mvc.perform(get("/v1/users/" + name + "/collections"))).get("data")).isEmpty();
        // A private collection is the owner's alone.
        mvc.perform(get("/v1/collections/" + id)).andExpect(status().isNotFound());

        String etag = mvc.perform(bearer(get("/v1/collections/" + id), owner.token())).andReturn().getResponse()
            .getHeader("ETag");
        mvc.perform(bearer(patch("/v1/collections/" + id), owner.token()).contentType(MERGE_PATCH)
            .header("If-Match", etag).content("{\"name\":\"Desk at night\",\"visibility\":\"public\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Desk at night"));
        mvc.perform(bearer(patch("/v1/collections/" + id), owner.token()).contentType(MERGE_PATCH)
            .header("If-Match", etag).content("{\"name\":\"Stale\"}"))
            .andExpect(status().isPreconditionFailed());
        mvc.perform(bearer(patch("/v1/collections/" + id), owner.token()).contentType(MERGE_PATCH)
            .header("If-Match", "*").content("{\"name\":\"\"}"))
            .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.errors[0].pointer").value("/name"));
        assertThat(body(mvc.perform(get("/v1/users/" + name + "/collections"))).get("data")).hasSize(1);

        Member other = newMember("Not The Owner");
        mvc.perform(bearer(delete("/v1/collections/" + id), other.token())).andExpect(status().isNotFound());
        mvc.perform(bearer(delete("/v1/collections/" + id), owner.token())).andExpect(status().isNoContent());
        mvc.perform(get("/v1/collections/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void addAndRemoveBuildsAndSwitches() throws Exception {
        Member owner = newMember("Folder Maker");
        Member stranger = newMember("Other Builder");
        username(owner);
        UUID mine = saveBuild(owner, "My Private", "private");
        UUID theirs = saveBuild(stranger, "Their Public", "public");
        UUID hidden = saveBuild(stranger, "Their Private", "private");
        String slug = switchSlug();
        String id = body(mvc.perform(bearer(post("/v1/me/collections"), owner.token())
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mix\",\"visibility\":\"public\"}")))
            .get("id").asString();

        for (String item : new String[] {
                "{\"kind\":\"build\",\"targetId\":\"" + mine + "\"}",
                "{\"kind\":\"build\",\"targetId\":\"" + theirs + "\"}",
                "{\"kind\":\"switch\",\"targetId\":\"" + slug + "\"}" }) {
            mvc.perform(bearer(post("/v1/collections/" + id + "/items"), owner.token())
                .contentType(MediaType.APPLICATION_JSON).content(item)).andExpect(status().isCreated());
        }
        mvc.perform(bearer(post("/v1/collections/" + id + "/items"), owner.token())
            .contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"switch\",\"targetId\":\"" + slug + "\"}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("already_in_collection"));
        mvc.perform(bearer(post("/v1/collections/" + id + "/items"), owner.token())
            .contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"build\",\"targetId\":\"" + hidden + "\"}"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].code").value("target_not_found"));
        mvc.perform(bearer(post("/v1/collections/" + id + "/items"), stranger.token())
            .contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"build\",\"targetId\":\"" + theirs + "\"}"))
            .andExpect(status().isNotFound());

        JsonNode own = body(mvc.perform(bearer(get("/v1/collections/" + id), owner.token())));
        assertThat(own.get("itemCount").asInt()).isEqualTo(3);
        // A visitor does not see the owner's private build inside a public collection.
        JsonNode seen = body(mvc.perform(get("/v1/collections/" + id)));
        assertThat(seen.get("items")).hasSize(2);

        String itemId = own.get("items").get(0).get("id").asString();
        for (int i = 0; i < 2; i++) {
            mvc.perform(bearer(delete("/v1/collections/" + id + "/items/" + itemId), owner.token()))
                .andExpect(status().isNoContent());
        }
        assertThat(body(mvc.perform(bearer(get("/v1/collections/" + id), owner.token()))).get("itemCount").asInt())
            .isEqualTo(2);
    }
}
