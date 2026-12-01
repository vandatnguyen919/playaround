package app.keylab.community.application;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.keylab.community.domain.Blocks;
import app.keylab.community.domain.BuildNotFound;
import app.keylab.community.domain.CannotBlockSelf;
import app.keylab.community.domain.Follows;
import app.keylab.community.domain.InvalidReport;
import app.keylab.community.domain.LikeableBuilds;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.Profiles;
import app.keylab.community.domain.ReportQueue;
import app.keylab.community.domain.UserNotFound;
import app.keylab.community.domain.Violation;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * US-23: block and unblock someone (SOC-13), and report a build or a profile
 * (SOC-12). Blocking ends any follow between the two; the blocked person then
 * gets 404 on the blocker's profile and cannot follow them. A report goes to
 * the moderation queue once per reporter and target.
 */
@PrimaryPort
@Service
public class BlockAndReport {

    private static final Set<String> REASONS = Set.of("spam", "offensive", "impersonation", "other");

    private final Profiles profiles;
    private final Blocks blocks;
    private final Follows follows;
    private final LikeableBuilds builds;
    private final ReportQueue reports;

    BlockAndReport(Profiles profiles, Blocks blocks, Follows follows, LikeableBuilds builds, ReportQueue reports) {
        this.profiles = profiles;
        this.blocks = blocks;
        this.follows = follows;
        this.builds = builds;
        this.reports = reports;
    }

    /** @throws UserNotFound when no one has the username, or they blocked the member first */
    @Transactional
    public void block(UUID member, String username) {
        Profile target = other(member, username, "cannot_block_self");
        blocks.add(member, target.owner());
        follows.remove(member, target.owner());
        follows.remove(target.owner(), member);
    }

    @Transactional
    public void unblock(UUID member, String username) {
        profiles.byUsername(username).ifPresent((target) -> blocks.remove(member, target.owner()));
    }

    /**
     * @param targetId a build's id, or a profile's username
     * @throws InvalidReport for a reason or note that breaks a rule (422)
     */
    @Transactional
    public void report(UUID member, String targetType, String targetId, String reason, String note) {
        String cleanNote = note == null || note.isBlank() ? null : note.strip();
        if (reason == null || !REASONS.contains(reason)) {
            throw new InvalidReport(List.of(new Violation("/reason", "invalid",
                    "Choose spam, offensive, impersonation or other.")));
        }
        if (cleanNote != null && cleanNote.codePointCount(0, cleanNote.length()) > 500) {
            throw new InvalidReport(List.of(new Violation("/note", "too_long", "Keep the note to 500 characters.")));
        }
        if ("profile".equals(targetType)) {
            Profile target = other(member, targetId, "cannot_report_self");
            reports.file(member, "profile", target.owner(), reason, cleanNote);
        }
        else if ("build".equals(targetType)) {
            UUID build = parse(targetId);
            if (build == null || !builds.visibleTo(member, build)) {
                throw new BuildNotFound(build);
            }
            reports.file(member, "build", build, reason, cleanNote);
        }
        else {
            throw new InvalidReport(List.of(new Violation("/targetType", "invalid", "Report a build or a profile.")));
        }
    }

    private Profile other(UUID member, String username, String selfCode) {
        Profile target = profiles.byUsername(username == null ? "" : username)
            .filter((p) -> !blocks.has(p.owner(), member))
            .orElseThrow(() -> new UserNotFound(username));
        if (target.owner().equals(member)) {
            throw new CannotBlockSelf(selfCode);
        }
        return target;
    }

    private static UUID parse(String id) {
        try {
            return id == null ? null : UUID.fromString(id);
        }
        catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
