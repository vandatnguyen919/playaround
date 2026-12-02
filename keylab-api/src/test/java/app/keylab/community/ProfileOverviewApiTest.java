package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** US-16: ME-01 shows stats, sound signature and badges worked out from the member's builds. */
class ProfileOverviewApiTest extends CommunityTest {

    @Test
    void aNewMemberHasZeroStatsNoSignatureAndNoBadges() throws Exception {
        JsonNode me = me(newMember("Fresh Start"));
        assertThat(me.get("stats").get("builds").asInt()).isZero();
        assertThat(me.get("stats").get("likesReceived").asInt()).isZero();
        // Follows (US-18) and switches tried have no source yet: left out, the app shows a placeholder.
        assertThat(me.get("stats").has("switchesTried")).isFalse();
        assertThat(me.get("soundSignature").isNull()).isTrue();
        assertThat(me.get("badges").isEmpty()).isTrue();
    }

    @Test
    void statsSignatureAndBadgesComeFromTheBuilds() throws Exception {
        Member member = newMember("Thock Wise");
        UUID shown = saveBuild(member, "Night Thock", "public");
        UUID hidden = saveBuild(member, "Quiet One", "private");
        jdbc.sql("UPDATE builds.builds SET like_count = 5 WHERE id = ?").param(shown).update();
        // A third mod on the private build earns Mod master; private builds count for badges.
        jdbc.sql("""
                INSERT INTO builds.build_version_mods (version_id, mod_slug, level, position)
                SELECT current_version_id, 'tuned-stabs', NULL, 2 FROM builds.builds WHERE id = ?
                """).param(hidden).update();

        JsonNode me = me(member);
        assertThat(me.get("stats").get("builds").asInt()).isEqualTo(2);
        assertThat(me.get("stats").get("likesReceived").asInt()).isEqualTo(5);

        JsonNode sig = me.get("soundSignature");
        assertThat(sig.get("profile").asString()).isEqualTo("deep");
        assertThat(sig.get("position").asInt()).isEqualTo(37);
        assertThat(sig.get("layout").asString()).isEqualTo("65");
        assertThat(sig.get("layoutShare").asDouble()).isEqualTo(1.0);
        assertThat(sig.get("mostPlayed")).hasSize(1);
        assertThat(sig.get("mostPlayed").get(0).get("switch").get("slug").asString()).isEqualTo(switchSlug());
        assertThat(sig.get("mostPlayed").get(0).get("plays").asInt()).isEqualTo(2);

        assertThat(me.get("badges")).extracting((b) -> b.get("slug").asString())
            .containsExactly("first-build", "mod-master");
    }
}
