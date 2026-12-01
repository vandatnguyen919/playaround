package app.keylab.community.domain;

/**
 * A rule of community said no. Each subtype is one stable reason; the web
 * adapter maps it to its RFC 9457 problem (adapter/in/web/CommunityProblems),
 * so nothing in the domain knows about HTTP.
 */
public abstract class CommunityException extends RuntimeException {

    protected CommunityException(String message) {
        super(message);
    }
}
