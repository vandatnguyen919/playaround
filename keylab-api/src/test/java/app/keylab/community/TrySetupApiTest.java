package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.api.Test;

/** US-19: SOC-01 says whether visitors, guests too, may try the owner's setup. */
class TrySetupApiTest extends CommunityTest {

    @Test
    void trySetupIsOnUntilTheOwnerTurnsItOff() throws Exception {
        Member owner = newMember("Setup Sharer");
        String name = username(owner);
        assertThat(body(mvc.perform(get("/v1/users/" + name))).get("allowTrySetup").asBoolean()).isTrue();

        jdbc.sql("UPDATE community.profiles SET allow_try_setup = false WHERE user_id = ?").param(owner.id()).update();
        assertThat(body(mvc.perform(get("/v1/users/" + name))).get("allowTrySetup").asBoolean()).isFalse();
    }
}
