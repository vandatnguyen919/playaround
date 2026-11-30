package app.keylab.community.onboarding;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import app.keylab.shared.problem.ApiProblem;
import app.keylab.shared.problem.FieldError;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ME-06 (US-01): a member's onboarding answers. A thin service (modulith-plan
 * "Inside a thin module"): it checks each answer is one the app offers and
 * keeps the latest ones; skipped questions are null. Answering again replaces
 * the answers, as a PUT does, and keeps the first {@code answered_at}.
 */
@Service
public class Onboarding {

    private final JdbcClient jdbc;

    Onboarding(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public OnboardingAnswers of(UUID member) {
        return jdbc.sql("""
                SELECT experience, sound_profile, layout, answered_at
                FROM community.onboarding WHERE user_id = :member
                """)
            .param("member", member)
            .query((rs, n) -> new OnboardingAnswers(rs.getString("experience"), rs.getString("sound_profile"),
                    rs.getString("layout"), rs.getTimestamp("answered_at").toInstant()))
            .optional()
            .orElse(OnboardingAnswers.NOT_YET);
    }

    /**
     * @throws ApiProblem 422 with each answer that is not offered
     */
    @Transactional
    public void answer(UUID member, String experience, String soundProfile, String layout) {
        List<FieldError> wrong = new ArrayList<>();
        check("/experience", experience, OnboardingAnswers.EXPERIENCES, wrong);
        check("/soundProfile", soundProfile, OnboardingAnswers.SOUND_PROFILES, wrong);
        check("/layout", layout, OnboardingAnswers.LAYOUTS, wrong);
        if (!wrong.isEmpty()) {
            throw ApiProblem.validation(wrong);
        }
        jdbc.sql("""
                INSERT INTO community.onboarding (user_id, experience, sound_profile, layout)
                VALUES (:member, :experience, :sound, :layout)
                ON CONFLICT (user_id) DO UPDATE
                SET experience = excluded.experience, sound_profile = excluded.sound_profile,
                    layout = excluded.layout
                """)
            .param("member", member)
            .param("experience", experience)
            .param("sound", soundProfile)
            .param("layout", layout)
            .update();
    }

    private static void check(String pointer, String value, List<String> offered, List<FieldError> wrong) {
        if (value != null && !offered.contains(value)) {
            wrong.add(new FieldError(pointer, "invalid", "Use one of " + String.join(", ", offered) + "."));
        }
    }
}
