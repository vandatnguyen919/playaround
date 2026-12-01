package app.keylab.community.onboarding;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * A member's onboarding answers (US-01). Each question can be skipped, so
 * each answer may be null. {@code answeredAt} is null until the member has
 * finished or skipped onboarding once.
 */
public record OnboardingAnswers(String experience, String soundProfile, String layout, Instant answeredAt) {

    static final List<String> EXPERIENCES = List.of("new", "built_one", "many");
    static final List<String> SOUND_PROFILES = List.of("deep", "poppy", "clacky", "muted");
    static final List<String> LAYOUTS = List.of("60", "65", "75", "tkl", "full");

    static final OnboardingAnswers NOT_YET = new OnboardingAnswers(null, null, null, null);

    static final Set<String> FIELDS = Set.of("experience", "soundProfile", "layout");
}
