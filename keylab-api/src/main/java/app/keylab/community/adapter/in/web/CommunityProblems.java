package app.keylab.community.adapter.in.web;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import app.keylab.community.domain.AlreadyCollected;
import app.keylab.community.domain.BuildNotFound;
import app.keylab.community.domain.CannotBlockSelf;
import app.keylab.community.domain.InvalidReport;
import app.keylab.community.domain.CollectionChangedMeanwhile;
import app.keylab.community.domain.CollectionNotFound;
import app.keylab.community.domain.InvalidCollection;
import app.keylab.community.domain.CannotFollowSelf;
import app.keylab.community.domain.CommunityException;
import app.keylab.community.domain.UserNotFound;
import app.keylab.community.domain.InvalidProfile;
import app.keylab.community.domain.ProfileChangedMeanwhile;
import app.keylab.community.domain.UsernameTaken;
import app.keylab.shared.problem.ApiProblem;
import app.keylab.shared.problem.FieldError;
import app.keylab.shared.problem.ProblemAdvice;
import app.keylab.shared.problem.ProblemTypes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Community's domain errors as RFC 9457 problems. Ordered before the shared
 * {@link ProblemAdvice}, whose catch-all would otherwise answer 500.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class CommunityProblems {

    private static final Logger log = LoggerFactory.getLogger(CommunityProblems.class);

    @ExceptionHandler(CommunityException.class)
    ResponseEntity<Object> community(CommunityException error, HttpServletRequest request) {
        return ProblemAdvice.respond(problem(error), request);
    }

    static ApiProblem problem(CommunityException error) {
        return switch (error) {
            case InvalidProfile invalid -> ApiProblem.validation(invalid.violations().stream()
                .map((v) -> new FieldError(v.pointer(), v.code(), v.message()))
                .toList());
            // US-24: a taken username is a 409 that still names the field, so the form shows it there.
            case UsernameTaken taken -> ApiProblem.of(ProblemTypes.CONFLICT, "username_taken",
                    "That username is taken", List.of(new FieldError("/username", "username_taken",
                            "@" + taken.username() + " is taken. Try another.")));
            case ProfileChangedMeanwhile changed -> ApiProblem.of(ProblemTypes.PRECONDITION_FAILED);
            case UserNotFound missing -> ApiProblem.of(ProblemTypes.NOT_FOUND, "user_not_found", "User not found",
                    "There is no one at @" + missing.username() + ".");
            case BuildNotFound missing -> ApiProblem.of(ProblemTypes.NOT_FOUND, "build_not_found",
                    "Build not found");
            case InvalidCollection invalid -> ApiProblem.validation(invalid.violations().stream()
                .map((v) -> new FieldError(v.pointer(), v.code(), v.message()))
                .toList());
            case CollectionNotFound missing -> ApiProblem.of(ProblemTypes.NOT_FOUND, "collection_not_found",
                    "Collection not found");
            case AlreadyCollected again -> ApiProblem.of(ProblemTypes.CONFLICT, "already_in_collection",
                    "Already in this collection");
            case CollectionChangedMeanwhile changed -> ApiProblem.of(ProblemTypes.PRECONDITION_FAILED);
            case InvalidReport invalid -> ApiProblem.validation(invalid.violations().stream()
                .map((v) -> new FieldError(v.pointer(), v.code(), v.message()))
                .toList());
            case CannotBlockSelf self -> ApiProblem.of(ProblemTypes.CONFLICT, self.code(),
                    "cannot_block_self".equals(self.code()) ? "You can't block yourself" : "You can't report yourself");
            case CannotFollowSelf self -> ApiProblem.of(ProblemTypes.CONFLICT, "cannot_follow_self",
                    "You can't follow yourself");
            default -> {
                log.error("No problem mapped for {}", error.getClass().getName(), error);
                yield ApiProblem.of(ProblemTypes.INTERNAL);
            }
        };
    }
}
