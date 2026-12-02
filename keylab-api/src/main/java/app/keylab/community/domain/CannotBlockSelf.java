package app.keylab.community.domain;

/** Blocking yourself (SOC-13) or reporting yourself (SOC-12) (409). */
public class CannotBlockSelf extends CommunityException {

    private final String code;

    public CannotBlockSelf(String code) {
        super("Not on yourself: " + code);
        this.code = code;
    }

    /** {@code cannot_block_self} or {@code cannot_report_self}. */
    public String code() {
        return code;
    }
}
