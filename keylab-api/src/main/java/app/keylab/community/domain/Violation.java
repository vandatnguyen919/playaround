package app.keylab.community.domain;

/**
 * One field that breaks a profile rule.
 *
 * @param pointer JSON Pointer of the field, such as {@code /links/website}
 * @param code stable reason, such as {@code too_long}
 * @param message text for the person, from the Edit profile design
 */
public record Violation(String pointer, String code, String message) {
}
