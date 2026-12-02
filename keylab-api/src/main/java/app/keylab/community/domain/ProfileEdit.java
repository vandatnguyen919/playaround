package app.keylab.community.domain;

import java.util.UUID;

/**
 * Everything ME-02 edits: the header fields of US-24, and the daily driver
 * and public tabs of US-26.
 *
 * @param dailyDriver the pinned build, or null for none
 */
public record ProfileEdit(ProfileFields fields, UUID dailyDriver, PublicTabs tabs) {

    public ProfileEdit {
        tabs = tabs == null ? PublicTabs.ALL : tabs;
    }
}
