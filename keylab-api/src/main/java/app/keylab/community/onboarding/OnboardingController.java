package app.keylab.community.onboarding;

import java.util.ArrayList;
import java.util.List;

import app.keylab.shared.UserId;
import app.keylab.shared.problem.ApiProblem;
import app.keylab.shared.problem.FieldError;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;

/**
 * ME-06 (US-01): {@code GET} and {@code PUT /v1/me/onboarding}. The app reads
 * {@code answeredAt} to show onboarding once per account, and puts the
 * answers when the member finishes or skips it. A skipped question is null or
 * left out.
 */
@RestController
class OnboardingController {

    private final Onboarding onboarding;

    OnboardingController(Onboarding onboarding) {
        this.onboarding = onboarding;
    }

    @GetMapping("/v1/me/onboarding")
    OnboardingAnswers read(@AuthenticationPrincipal Jwt jwt) {
        return onboarding.of(UserId.of(jwt).value());
    }

    @PutMapping(path = "/v1/me/onboarding", consumes = "application/json")
    ResponseEntity<Void> answer(@RequestBody JsonNode body, @AuthenticationPrincipal Jwt jwt) {
        if (!body.isObject()) {
            throw ApiProblem.validation(List.of(new FieldError("", "type", "Send a JSON object.")));
        }
        List<FieldError> wrong = new ArrayList<>();
        for (String name : body.propertyNames()) {
            if (!OnboardingAnswers.FIELDS.contains(name)) {
                wrong.add(new FieldError("/" + name, "unknown", "This field is not part of onboarding."));
            }
        }
        String experience = text(body, "experience", wrong);
        String sound = text(body, "soundProfile", wrong);
        String layout = text(body, "layout", wrong);
        if (!wrong.isEmpty()) {
            throw ApiProblem.validation(wrong);
        }
        onboarding.answer(UserId.of(jwt).value(), experience, sound, layout);
        return ResponseEntity.noContent().build();
    }

    private static String text(JsonNode body, String field, List<FieldError> wrong) {
        JsonNode node = body.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isString()) {
            wrong.add(new FieldError("/" + field, "type", "Must be a string or null."));
            return null;
        }
        return node.asString();
    }
}
