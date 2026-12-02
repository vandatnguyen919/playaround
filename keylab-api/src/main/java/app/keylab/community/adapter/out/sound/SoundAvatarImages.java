package app.keylab.community.adapter.out.sound;

import java.util.UUID;

import app.keylab.community.domain.Avatar;
import app.keylab.community.domain.AvatarImages;
import app.keylab.sound.SoundApi;

import org.springframework.stereotype.Component;

/** {@link AvatarImages} through {@link SoundApi}, which owns uploads. */
@Component
class SoundAvatarImages implements AvatarImages {

    private final SoundApi sound;

    SoundAvatarImages(SoundApi sound) {
        this.sound = sound;
    }

    @Override
    public Ticket ticket(UUID member, String contentType, Long bytes, String fileName) {
        SoundApi.UploadTicket t = sound.avatarTicket(member, contentType, bytes, fileName);
        return new Ticket(t.uploadId(), t.url(), t.expiresAt(), t.headers());
    }

    @Override
    public String store(UUID member, UUID uploadId, Avatar.Crop crop) {
        return sound.useAvatar(uploadId, member, crop.x(), crop.y(), crop.size());
    }
}
