package app.keylab.community.query;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import app.keylab.builds.BuildSummary;
import app.keylab.builds.BuildsApi;
import app.keylab.catalog.SwitchCards;
import app.keylab.catalog.SwitchCards.SwitchCard;

import org.springframework.stereotype.Component;

/**
 * What a profile shows under its header (US-16): stats, sound signature and
 * badges, worked out from the member's builds as {@code builds} answers them.
 *
 * <ul>
 * <li>Stats: builds, likes received, followers and following (US-18) are
 * real counts; switches tried has no source yet, so it is left out and the
 * app shows a placeholder.</li>
 * <li>Sound signature: the switches of the member's builds. A switch's
 * "plays" are how many builds use it, the profile is the most used sound
 * profile, the position is where those profiles sit between deep (0) and
 * bright (100), and the layout is the most used one with its share. None
 * without builds.</li>
 * <li>Badges: first build (the first build saved) and mod master (a build
 * with three or more mods), from every build the member has, private ones
 * too. Tried 25 switches and Featured on landing have no source yet.</li>
 * </ul>
 */
@Component
public class ProfileOverview {

    /** The meter zones' centres, from deep (muted) to bright (clacky), as ProfileDesktop draws them. */
    static final Map<String, Double> ZONE = Map.of("muted", 12.0, "deep", 37.0, "poppy", 63.0, "clacky", 88.0);
    static final int MOST_PLAYED = 3;
    static final int MOD_MASTER_MODS = 3;

    private final BuildsApi builds;
    private final SwitchCards switches;
    private final FollowsView follows;

    ProfileOverview(BuildsApi builds, SwitchCards switches, FollowsView follows) {
        this.builds = builds;
        this.switches = switches;
        this.follows = follows;
    }

    /** A profile's overview. */
    public record Overview(Map<String, Object> stats, Map<String, Object> soundSignature,
            List<Map<String, Object>> badges) {
    }

    /** @param own true for the owner's view, where private builds count too */
    /** Switch cards by slug, for collections. */
    public Map<String, Map<String, Object>> switchCards(java.util.Collection<String> slugs) {
        Map<String, Map<String, Object>> out = new HashMap<>();
        switches.bySlug(slugs).forEach((c) -> out.put(c.slug(), card(c)));
        return out;
    }

    public Overview of(UUID owner, boolean own) {
        List<BuildSummary> all = builds.ofOwner(owner, true);
        List<BuildSummary> shown = own ? all : all.stream().filter((b) -> "public".equals(b.visibility())).toList();
        Map<String, Object> stats = stats(shown);
        FollowsView.Counts counts = follows.counts(owner);
        stats.put("followers", counts.followers());
        stats.put("following", counts.following());
        return new Overview(stats, signature(shown), badges(all));
    }

    static Map<String, Object> stats(List<BuildSummary> shown) {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("builds", shown.size());
        stats.put("likesReceived", shown.stream()
            .filter((b) -> "public".equals(b.visibility()))
            .mapToInt(BuildSummary::likeCount)
            .sum());
        return stats;
    }

    Map<String, Object> signature(List<BuildSummary> shown) {
        if (shown.isEmpty()) {
            return null;
        }
        Map<String, Long> plays = shown.stream()
            .filter((b) -> b.switchSlug() != null)
            .collect(Collectors.groupingBy(BuildSummary::switchSlug, Collectors.counting()));
        Map<String, SwitchCard> cards = switches.bySlug(plays.keySet()).stream()
            .collect(Collectors.toMap(SwitchCard::slug, Function.identity()));

        Map<String, Long> profiles = new HashMap<>();
        double weighted = 0;
        long weight = 0;
        for (Map.Entry<String, Long> e : plays.entrySet()) {
            SwitchCard card = cards.get(e.getKey());
            if (card == null || card.profile() == null || !ZONE.containsKey(card.profile())) {
                continue;
            }
            profiles.merge(card.profile(), e.getValue(), Long::sum);
            weighted += ZONE.get(card.profile()) * e.getValue();
            weight += e.getValue();
        }

        Map<String, Object> sig = new LinkedHashMap<>();
        sig.put("profile", top(profiles).orElse(null));
        sig.put("position", weight == 0 ? null : (int) Math.round(weighted / weight));
        List<Map<String, Object>> most = new ArrayList<>();
        plays.entrySet().stream()
            .filter((e) -> cards.containsKey(e.getKey()))
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                .thenComparing((e) -> cards.get(e.getKey()).name()))
            .limit(MOST_PLAYED)
            .forEach((e) -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("switch", card(cards.get(e.getKey())));
                row.put("plays", e.getValue());
                most.add(row);
            });
        sig.put("mostPlayed", most);
        Map<String, Long> layouts = shown.stream()
            .filter((b) -> b.layout() != null)
            .collect(Collectors.groupingBy(BuildSummary::layout, Collectors.counting()));
        Optional<String> layout = top(layouts);
        sig.put("layout", layout.orElse(null));
        sig.put("layoutShare", layout.map((l) -> Math.round(100.0 * layouts.get(l) / shown.size()) / 100.0).orElse(null));
        return sig;
    }

    /** The most counted key; ties go to the first in name order. */
    private static Optional<String> top(Map<String, Long> counts) {
        return counts.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
            .map(Map.Entry::getKey)
            .findFirst();
    }

    static Map<String, Object> card(SwitchCard c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("slug", c.slug());
        m.put("name", c.name());
        m.put("brand", c.brand());
        m.put("type", c.type());
        m.put("profile", c.profile());
        m.put("stemColor", c.stemColor());
        m.put("forceG", c.forceG());
        m.put("actuationMm", c.actuationMm());
        m.put("travelMm", c.travelMm());
        m.put("soundStatus", c.soundStatus());
        return m;
    }

    static List<Map<String, Object>> badges(List<BuildSummary> all) {
        List<Map<String, Object>> out = new ArrayList<>();
        all.stream().map(BuildSummary::createdAt).min(Comparator.naturalOrder())
            .ifPresent((at) -> out.add(badge("first-build", "First build", at)));
        all.stream().filter((b) -> b.mods().size() >= MOD_MASTER_MODS).map(BuildSummary::createdAt)
            .min(Comparator.naturalOrder())
            .ifPresent((at) -> out.add(badge("mod-master", "Mod master", at)));
        return out;
    }

    private static Map<String, Object> badge(String slug, String name, Instant at) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("slug", slug);
        b.put("name", name);
        b.put("earnedAt", at);
        return b;
    }
}
