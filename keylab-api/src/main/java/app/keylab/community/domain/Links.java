package app.keylab.community.domain;

/**
 * The buttons on a profile (US-24). Each one is optional (null). YouTube and
 * Instagram are handles, without the site part the form shows in front.
 */
public record Links(String website, String youtube, String instagram, String discord) {

    public static final Links NONE = new Links(null, null, null, null);
}
