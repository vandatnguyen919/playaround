package app.keylab.community;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import app.keylab.shared.security.Roles;
import app.keylab.testing.IntegrationTest;
import app.keylab.testing.StubJwks;
import app.keylab.testing.TestTokens;

import org.junit.jupiter.api.Test;

import org.hamcrest.Matchers;
import org.springframework.http.MediaType;

/** ME-06 (US-01): the onboarding answers, once per account. */
class OnboardingApiTest extends IntegrationTest {

    static final String ONBOARDING = "/v1/me/onboarding";

    final String member = TestTokens.sign(StubJwks.KEY,
            StubJwks.claims(Roles.USER).subject(UUID.randomUUID().toString()).build());

    @Test
    void aNewMemberHasNotAnsweredThenTheAnswersAreKeptAndCanBeReplaced() throws Exception {
        mvc.perform(bearer(get(ONBOARDING), member))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.answeredAt").doesNotExist())
            .andExpect(jsonPath("$.layout").doesNotExist());

        mvc.perform(bearer(put(ONBOARDING), member).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"experience\": \"built_one\", \"soundProfile\": \"deep\", \"layout\": \"75\" }"))
            .andExpect(status().isNoContent());
        mvc.perform(bearer(get(ONBOARDING), member))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.experience").value("built_one"))
            .andExpect(jsonPath("$.soundProfile").value("deep"))
            .andExpect(jsonPath("$.layout").value("75"))
            .andExpect(jsonPath("$.answeredAt").value(Matchers.notNullValue()));

        // Each question can be skipped: null or left out.
        mvc.perform(bearer(put(ONBOARDING), member).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"experience\": null, \"layout\": \"tkl\" }"))
            .andExpect(status().isNoContent());
        mvc.perform(bearer(get(ONBOARDING), member))
            .andExpect(jsonPath("$.experience").doesNotExist())
            .andExpect(jsonPath("$.soundProfile").doesNotExist())
            .andExpect(jsonPath("$.layout").value("tkl"))
            .andExpect(jsonPath("$.answeredAt").value(Matchers.notNullValue()));
    }

    @Test
    void skippingEverythingStillCountsAsOnboarded() throws Exception {
        mvc.perform(bearer(put(ONBOARDING), member).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isNoContent());
        mvc.perform(bearer(get(ONBOARDING), member))
            .andExpect(jsonPath("$.answeredAt").value(Matchers.notNullValue()));
    }

    @Test
    void answersTheAppDoesNotOfferAreNamed() throws Exception {
        mvc.perform(bearer(put(ONBOARDING), member).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"experience\": \"expert\", \"soundProfile\": 3, \"layout\": \"100\", \"theme\": \"ink\" }"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[*].pointer", Matchers.containsInAnyOrder(
                    "/theme", "/soundProfile")));
        mvc.perform(bearer(put(ONBOARDING), member).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"experience\": \"expert\", \"layout\": \"100\" }"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors[*].pointer", Matchers.containsInAnyOrder("/experience", "/layout")));
        mvc.perform(bearer(get(ONBOARDING), member)).andExpect(jsonPath("$.answeredAt").doesNotExist());
    }

    @Test
    void guestsAreAskedToSignIn() throws Exception {
        mvc.perform(get(ONBOARDING)).andExpect(status().isUnauthorized());
        mvc.perform(put(ONBOARDING).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
    }
}
