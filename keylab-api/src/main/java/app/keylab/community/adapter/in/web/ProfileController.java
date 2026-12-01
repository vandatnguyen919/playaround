package app.keylab.community.adapter.in.web;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.keylab.community.application.CheckUsername;
import app.keylab.community.application.EditProfile;
import app.keylab.community.application.OpenProfile;
import app.keylab.community.domain.Profile;
import app.keylab.community.query.ProfileBuilds;
import app.keylab.shared.UserId;
import app.keylab.shared.concurrency.ETags;
import app.keylab.shared.concurrency.IfMatch;
import app.keylab.shared.patch.JsonMergePatch;
import app.keylab.shared.problem.ApiProblem;
import app.keylab.shared.problem.ProblemTypes;
import app.keylab.shared.security.Roles;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * US-24, US-26: ME-01 {@code GET /v1/me} (the header fields so far; US-16 adds the
 * rest), ME-02 {@code PATCH /v1/me/profile} (JSON Merge Patch with
 * If-Match) and ME-03 {@code GET /v1/usernames/{username}/availability}.
 * Members only. The first read makes the member's profile.
 */
@RestController
@PreAuthorize("hasRole('" + Roles.USER + "')")
class ProfileController {

    static final String MERGE_PATCH = "application/merge-patch+json";
    private static final CacheControl PRIVATE = CacheControl.noStore().cachePrivate();

    private final OpenProfile openProfile;
    private final EditProfile editProfile;
    private final CheckUsername checkUsername;
    private final ProfileBuilds profileBuilds;
    private final JsonMapper json;

    ProfileController(OpenProfile openProfile, EditProfile editProfile, CheckUsername checkUsername,
            ProfileBuilds profileBuilds, JsonMapper json) {
        this.profileBuilds = profileBuilds;
        this.openProfile = openProfile;
        this.editProfile = editProfile;
        this.checkUsername = checkUsername;
        this.json = json;
    }

    @GetMapping("/v1/me")
    ResponseEntity<Map<String, Object>> me(@AuthenticationPrincipal Jwt jwt) {
        Profile profile = openProfile.of(member(jwt), jwt.getClaimAsString("name"),
                jwt.getClaimAsString("preferred_username"));
        return answer(profile, jwt);
    }

    @PatchMapping(path = "/v1/me/profile", consumes = MERGE_PATCH)
    ResponseEntity<Map<String, Object>> edit(@RequestBody JsonNode patch,
            @RequestHeader(name = "If-Match", required = false) String ifMatch, @AuthenticationPrincipal Jwt jwt) {
        if (patch == null || !patch.isObject()) {
            throw ApiProblem.of(ProblemTypes.BAD_REQUEST, "invalid_body", "Send a JSON Merge Patch object");
        }
        Profile profile = editProfile.edit(member(jwt), jwt.getClaimAsString("name"),
                jwt.getClaimAsString("preferred_username"), (version) -> IfMatch.check(ifMatch, ETags.of(version)),
                (current) -> {
                    ProfileJson.checkPatch(patch);
                    return ProfileJson.read(JsonMergePatch.apply(ProfileJson.editable(current, json), patch));
                });
        return answer(profile, jwt);
    }

    @GetMapping("/v1/usernames/{username}/availability")
    ResponseEntity<Map<String, Object>> availability(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        Map<String, Object> body = checkUsername.check(member(jwt), username)
            .<Map<String, Object>>map((reason) -> Map.of("available", false,
                    "reason", reason.name().toLowerCase(java.util.Locale.ROOT)))
            .orElseGet(() -> Map.of("available", true));
        return ResponseEntity.ok().cacheControl(PRIVATE).body(body);
    }

    private ResponseEntity<Map<String, Object>> answer(Profile profile, Jwt jwt) {
        return ResponseEntity.ok()
            .cacheControl(PRIVATE)
            .eTag(ETags.of(profile.version()))
            .body(ProfileJson.me(profile, jwt.getClaimAsString("email"), roles(jwt), profileBuilds
                .dailyDriver(profile.owner(), profile.dailyDriver())
                .map((build) -> BuildViews.build(build, ProfileJson.ref(profile), null))
                .orElse(null)));
    }

    private static UUID member(Jwt jwt) {
        return UserId.of(jwt).value();
    }

    /** The caller's KeyLab realm roles, as the {@code Me} schema lists them. */
    private static Collection<String> roles(Jwt jwt) {
        Object access = jwt.getClaim("realm_access");
        if (access instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
            return roles.stream()
                .map(String::valueOf)
                .filter(List.of(Roles.USER, Roles.VIEWER, Roles.EDITOR, Roles.ADMIN)::contains)
                .toList();
        }
        return List.of();
    }
}
