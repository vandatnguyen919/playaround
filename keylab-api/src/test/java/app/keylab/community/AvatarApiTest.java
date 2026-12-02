package app.keylab.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import tools.jackson.databind.JsonNode;

/** US-25: ME-04 uploads and crops an avatar, ME-05 goes back to initials on the chosen colour. */
class AvatarApiTest extends CommunityTest {

    static final String BFF = "/bff/keylab";

    @Test
    void aMemberUploadsAndCropsAnAvatarThenRemovesIt() throws Exception {
        Member member = newMember("Avatar Owner");
        String before = eTag(member);
        UUID upload = uploaded(member, image(800, 600, "png"), "image/png");

        JsonNode me = body(mvc.perform(bearer(put("/v1/me/avatar"), member.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"uploadId\": \"" + upload + "\", \"crop\": { \"x\": 400, \"y\": 100, \"size\": 400 } }"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.avatarUrl", Matchers.matchesPattern("/bff/keylab/v1/assets/avatars/[0-9a-f]{64}\\.png"))));
        assertThat(eTag(member)).isNotEqualTo(before);

        // The stored avatar is the crop, 400 px square: the right half of the image is blue.
        String asset = me.get("avatarUrl").asString().substring(BFF.length());
        byte[] png = mvc.perform(get(asset)).andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "image/png"))
            .andReturn().getResponse().getContentAsByteArray();
        BufferedImage stored = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(stored.getWidth()).isEqualTo(400);
        assertThat(stored.getHeight()).isEqualTo(400);
        assertThat(new Color(stored.getRGB(200, 200))).isEqualTo(Color.BLUE);
        assertThat(jdbc.sql("SELECT avatar_crop_size FROM community.profiles WHERE user_id = ?")
            .param(member.id()).query(Integer.class).single()).isEqualTo(400);

        // An upload is used once.
        mvc.perform(bearer(put("/v1/me/avatar"), member.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"uploadId\": \"" + upload + "\", \"crop\": { \"x\": 0, \"y\": 0, \"size\": 400 } }"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].code").value("upload_already_used"));

        // Remove: back to initials on the colour the member chose.
        patchProfile(member, "{ \"avatarColor\": \"#c6f079\" }").andExpect(status().isOk())
            .andExpect(jsonPath("$.avatarColor").value("#C6F079"));
        mvc.perform(bearer(delete("/v1/me/avatar"), member.token())).andExpect(status().isNoContent());
        JsonNode after = me(member);
        assertThat(after.get("avatarUrl").isNull()).isTrue();
        assertThat(after.get("initials").asString()).isEqualTo("AO");
        assertThat(after.get("avatarColor").asString()).isEqualTo("#C6F079");
    }

    @Test
    void theWrongFileTypeOrATooSmallImageOrABadCropIsRefused() throws Exception {
        Member member = newMember("Picky One");
        mvc.perform(bearer(post("/v1/me/avatar/uploads"), member.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"contentType\": \"image/gif\", \"bytes\": 2000 }"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].pointer").value("/contentType"));

        UUID small = uploaded(member, image(300, 300, "jpg"), "image/jpeg");
        setAvatar(member, small, 0, 0, 400)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].code").value("image_too_small"));

        UUID big = uploaded(member, image(500, 500, "png"), "image/png");
        setAvatar(member, big, 200, 0, 400)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].pointer").value("/crop"));

        // Someone else's upload is no upload at all.
        Member other = newMember("Other One");
        setAvatar(other, big, 0, 0, 400)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].code").value("upload_not_found"));

        patchProfile(member, "{ \"avatarColor\": \"#123456\" }").andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[0].code").value("invalid_color"));
    }

    org.springframework.test.web.servlet.ResultActions setAvatar(Member member, UUID upload, int x, int y, int size)
            throws Exception {
        return mvc.perform(bearer(put("/v1/me/avatar"), member.token()).contentType(MediaType.APPLICATION_JSON)
            .content("{ \"uploadId\": \"%s\", \"crop\": { \"x\": %d, \"y\": %d, \"size\": %d } }"
                .formatted(upload, x, y, size)));
    }

    /** A ticket from ME-04 and the file PUT to its signed URL. */
    UUID uploaded(Member member, byte[] file, String contentType) throws Exception {
        JsonNode ticket = body(mvc.perform(bearer(post("/v1/me/avatar/uploads"), member.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"contentType\": \"" + contentType + "\", \"bytes\": " + file.length + " }"))
            .andExpect(status().isCreated()));
        mvc.perform(put(ticket.get("url").asString().substring(BFF.length())).content(file))
            .andExpect(status().isNoContent());
        return UUID.fromString(ticket.get("uploadId").asString());
    }

    /** Left half red, right half blue. */
    static byte[] image(int width, int height, String format) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, x < width / 2 ? Color.RED.getRGB() : Color.BLUE.getRGB());
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }
}
