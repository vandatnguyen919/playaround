package app.keylab.community.domain;

import java.util.Optional;
import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: where {@link Profile}s are kept ({@code community.profiles}). */
@SecondaryPort
public interface Profiles {

    Optional<Profile> load(UUID owner);

    /** The profile with this username, if any (SOC-01, US-17). */
    Optional<Profile> byUsername(String username);

    /** Profiles by owner, for UserRefs; an owner with no profile yet is left out. */
    java.util.List<Profile> byOwners(java.util.Collection<UUID> owners);

    /** Whether the owner keeps the profile private (US-17; Settings → Privacy sets it with US-29). */
    boolean isPrivate(UUID owner);

    /** Whether visitors may load the owner's daily driver in the playground (US-19). */
    boolean allowsTrySetup(UUID owner);

    /**
     * Writes a member's first profile unless they have one already or its
     * username is taken.
     *
     * @return false when nothing was written
     */
    boolean addIfAbsent(Profile profile);

    /** Whether a member other than {@code except} has this username. */
    boolean isTaken(String username, UUID except);

    /**
     * Writes the profile's fields, only while it is still at the version it
     * was loaded at.
     *
     * @throws ProfileChangedMeanwhile when another change got in first
     * @throws UsernameTaken when another member took the username meanwhile
     */
    void save(Profile profile);

    /** Unpins the build if it is the owner's daily driver; the profile's version moves then. */
    void clearPin(UUID owner, UUID buildId);

    /** Sets the uploaded avatar, or none (initials) for null; the profile's version moves. */
    void saveAvatar(UUID owner, Avatar avatar);
}
