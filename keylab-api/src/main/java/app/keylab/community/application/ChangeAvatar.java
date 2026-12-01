package app.keylab.community.application;

import java.util.UUID;

import app.keylab.community.domain.Avatar;
import app.keylab.community.domain.AvatarImages;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.Profiles;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ME-04 and ME-05 (US-25): a presigned upload for a new avatar, then the
 * avatar set from it with its crop; or back to initials on the chosen colour.
 */
@PrimaryPort
@Service
public class ChangeAvatar {

    private final OpenProfile openProfile;
    private final Profiles profiles;
    private final AvatarImages images;

    ChangeAvatar(OpenProfile openProfile, Profiles profiles, AvatarImages images) {
        this.openProfile = openProfile;
        this.profiles = profiles;
        this.images = images;
    }

    public AvatarImages.Ticket upload(UUID member, String contentType, Long bytes, String fileName) {
        return images.ticket(member, contentType, bytes, fileName);
    }

    @Transactional
    public Profile set(UUID member, String name, String keycloakUsername, UUID uploadId, Avatar.Crop crop) {
        openProfile.of(member, name, keycloakUsername);
        String url = images.store(member, uploadId, crop);
        profiles.saveAvatar(member, new Avatar(url, uploadId, crop));
        return profiles.load(member).orElseThrow();
    }

    @Transactional
    public Profile remove(UUID member, String name, String keycloakUsername) {
        Profile profile = openProfile.of(member, name, keycloakUsername);
        if (profile.avatar() == null) {
            return profile;
        }
        profiles.saveAvatar(member, null);
        return profiles.load(member).orElseThrow();
    }
}
