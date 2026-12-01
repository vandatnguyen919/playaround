package app.keylab.community.domain;

/** Why a member cannot take a username (ME-03 {@code reason}). */
public enum UsernameProblem {
    /** Not 3 to 20 of a-z 0-9 . _ */
    INVALID,
    /** A word KeyLab keeps for itself. */
    RESERVED,
    /** Another member has it. */
    TAKEN
}
