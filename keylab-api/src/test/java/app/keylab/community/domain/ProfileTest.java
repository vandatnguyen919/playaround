package app.keylab.community.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

/** US-24's profile rules, without Spring or a database. */
class ProfileTest {

    final Profile profile = Profile.first(UUID.randomUUID(), "Thockwise", "thockwise");

    @Test
    void editingTrimsAndDropsEmptyLinks() {
        profile.edit(new ProfileFields(" Thock Wise ", "thock.wise", " bio ", "", new Links(" ", null, "ig", "")));

        assertThat(profile.changed()).isTrue();
        assertThat(profile.fields()).isEqualTo(
                new ProfileFields("Thock Wise", "thock.wise", "bio", "", new Links(null, null, "ig", null)));
        assertThat(profile.initials()).isEqualTo("TW");
    }

    @Test
    void theSameFieldsAreNoChange() {
        profile.edit(new ProfileFields("Thockwise", "thockwise", "", "", Links.NONE));

        assertThat(profile.changed()).isFalse();
    }

    @Test
    void aBadEditNamesEveryFieldAndChangesNothing() {
        assertThatThrownBy(() -> profile.edit(new ProfileFields("", "UPPER", "x".repeat(161), "y".repeat(41),
                new Links("ftp://x", "a", "", "Discord"))))
            .isInstanceOfSatisfying(InvalidProfile.class, (e) -> assertThat(e.violations())
                .extracting(Violation::pointer)
                .containsExactly("/displayName", "/username", "/bio", "/location", "/links/website",
                        "/links/youtube", "/links/discord"));
        assertThat(profile.fields().displayName()).isEqualTo("Thockwise");
    }

    @Test
    void lengthsCountCharactersNotUtf16Units() {
        profile.edit(new ProfileFields("⌨".repeat(40), "thockwise", "🎹".repeat(160), "", Links.NONE));

        assertThat(profile.changed()).isTrue();
    }

    @Test
    void aFirstUsernameIsMadeFromKeycloaks() {
        assertThat(Usernames.suggest("Thock.Wise+x@example.com")).isEqualTo("thock.wisex");
        assertThat(Usernames.suggest("ab")).isEqualTo("abmember");
        assertThat(Usernames.suggest("admin")).isEqualTo("adminmember");
        assertThat(Usernames.suggest(null)).isEqualTo("member");
        assertThat(Usernames.suggest("a".repeat(30))).hasSize(20);
        assertThat(Usernames.withNumber("a".repeat(20), 12)).isEqualTo("a".repeat(18) + "12");
    }
}
