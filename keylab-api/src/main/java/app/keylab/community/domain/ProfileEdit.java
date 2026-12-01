package app.keylab.community.domain;

import java.util.UUID;

/**
 * Everything ME-02 edits: the header fields of US-24, and the daily driver
 * and public tabs of US-26, the avatar colour of US-25.
 *
 * @param dailyDriver the pinned build, or null for none
 * @param avatarColor the colour behind the initials (US-25)
 */
public record ProfileEdit(ProfileFields fields, UUID dailyDriver, PublicTabs tabs, String avatarColor) {

    public ProfileEdit {
        tabs = tabs == null ? PublicTabs.ALL : tabs;
    }
}
