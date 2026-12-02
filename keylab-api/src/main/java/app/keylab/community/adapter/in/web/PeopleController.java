package app.keylab.community.adapter.in.web;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import app.keylab.builds.BuildSummary;
import app.keylab.community.application.ViewProfiles;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.PublicTabs;
import app.keylab.community.domain.Visit;
import app.keylab.community.query.ActivityFeed;
import app.keylab.community.query.CollectionsView;
import app.keylab.community.query.CommunityGallery;
import app.keylab.community.query.LikesView;
import app.keylab.community.application.LikeBuilds;
import app.keylab.community.application.KeepCollections;
import app.keylab.community.application.BlockAndReport;
import app.keylab.community.query.BlocksView;
import app.keylab.community.domain.CollectionFields;
import app.keylab.shared.concurrency.ETags;
import app.keylab.shared.concurrency.IfMatch;
import app.keylab.shared.idempotency.IdempotencyKeys;
import app.keylab.shared.idempotency.IdempotencyKeys.Stored;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import app.keylab.community.query.FollowsView;
import app.keylab.community.application.FollowPeople;
import app.keylab.community.domain.Follows;
import app.keylab.shared.security.Roles;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import app.keylab.community.query.ProfileBuilds;
import app.keylab.community.query.ProfileOverview;
import app.keylab.shared.UserId;
import app.keylab.shared.paging.PageQuery;
import app.keylab.shared.paging.PageResult;
import app.keylab.shared.problem.ApiProblem;
import app.keylab.shared.problem.ProblemTypes;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * US-17, US-18: someone's profile as a visitor sees it, and following them. SOC-01 the profile, SOC-02
 * their builds, SOC-04 and SOC-05 their collections, SOC-06 their activity.
 * Guests are welcome. A private profile shows only its header
 * ({@code restricted: true}) and its lists answer {@code 403 profile_private};
 * a tab its owner hid answers {@code 403 tab_private}; the owner sees all.
 * Answers depend on who asks, so they are never cached.
 */
@RestController
class PeopleController {

    private static final CacheControl NO_STORE = CacheControl.noStore().cachePrivate();

    private final ViewProfiles viewProfiles;
    private final ProfileOverview overview;
    private final ProfileBuilds builds;
    private final CollectionsView collections;
    private final ActivityFeed activity;
    private final FollowsView followsView;
    private final FollowPeople followPeople;
    private final CommunityGallery gallery;
    private final LikesView likesView;
    private final LikeBuilds likeBuilds;
    private final KeepCollections keepCollections;
    private final BlockAndReport blockAndReport;
    private final BlocksView blocksView;
    private final IdempotencyKeys idempotencyKeys;
    private final JsonMapper json;

    PeopleController(ViewProfiles viewProfiles, ProfileOverview overview, ProfileBuilds builds,
            CollectionsView collections, ActivityFeed activity, FollowsView followsView, FollowPeople followPeople,
            CommunityGallery gallery, LikesView likesView, LikeBuilds likeBuilds, KeepCollections keepCollections,
            IdempotencyKeys idempotencyKeys, JsonMapper json, BlockAndReport blockAndReport, BlocksView blocksView) {
        this.blockAndReport = blockAndReport;
        this.blocksView = blocksView;
        this.keepCollections = keepCollections;
        this.idempotencyKeys = idempotencyKeys;
        this.json = json;
        this.gallery = gallery;
        this.likesView = likesView;
        this.likeBuilds = likeBuilds;
        this.followsView = followsView;
        this.followPeople = followPeople;
        this.viewProfiles = viewProfiles;
        this.overview = overview;
        this.builds = builds;
        this.collections = collections;
        this.activity = activity;
    }

    /** SOC-01. */
    @GetMapping("/v1/users/{username}")
    ResponseEntity<Map<String, Object>> profile(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        UUID viewer = viewer(jwt);
        Visit visit = visit(username, viewer);
        Profile profile = visit.profile();
        Map<String, Object> body = new LinkedHashMap<>(ProfileJson.header(profile));
        body.put("restricted", visit.restricted());
        body.put("self", visit.own());
        if (!visit.restricted()) {
            ProfileOverview.Overview o = overview.of(profile.owner(), visit.own());
            body.put("stats", o.stats());
            body.put("soundSignature", o.soundSignature());
            body.put("dailyDriver", builds.dailyDriver(profile.owner(), profile.dailyDriver())
                .map((b) -> BuildViews.build(b, ProfileJson.ref(profile), null))
                .orElse(null));
            body.put("badges", o.badges());
            // US-19: Try their setup shows while there is a daily driver and the owner allows it.
            body.put("allowTrySetup", viewProfiles.allowsTrySetup(profile.owner()));
            body.put("publicTabs", ProfileJson.tabs(profile.tabs()));
            body.put("collectionsLocked", visit.own() && collections.hasPrivate(profile.owner()));
        }
        // US-18: the caller's follow ("requested" while a private profile's owner has not approved it).
        Follows.Status mine = viewer == null || visit.own() ? null
                : viewProfiles.follow(viewer, profile.owner()).orElse(null);
        body.put("following", mine == Follows.Status.ACTIVE);
        body.put("followStatus", mine == null ? "none" : mine == Follows.Status.ACTIVE ? "following" : "requested");
        // US-23: the viewer blocked them, so the menu offers Unblock.
        body.put("blocked", viewProfiles.blocked(viewer, profile.owner()));
        body.put("followsYou", viewer != null && !visit.own() && viewProfiles.follow(profile.owner(), viewer)
            .filter((s) -> s == Follows.Status.ACTIVE).isPresent());
        return ResponseEntity.ok().cacheControl(NO_STORE).body(body);
    }

    /** SOC-07: follow, or ask to follow a private profile ({@code 202 requested}). Idempotent. */
    @PutMapping("/v1/me/following/{username}")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Map<String, Object>> follow(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        Follows.Status status = followPeople.follow(viewer(jwt), jwt.getClaimAsString("name"),
                jwt.getClaimAsString("preferred_username"), username);
        boolean requested = status == Follows.Status.REQUESTED;
        return ResponseEntity.status(requested ? HttpStatus.ACCEPTED : HttpStatus.OK)
            .cacheControl(NO_STORE)
            .body(Map.of("status", requested ? "requested" : "following"));
    }

    /** SOC-07: unfollow, or cancel a request. Idempotent. */
    @DeleteMapping("/v1/me/following/{username}")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Void> unfollow(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        followPeople.unfollow(viewer(jwt), username);
        return ResponseEntity.noContent().build();
    }

    /** SOC-08: who follows them, newest first. */
    @GetMapping("/v1/users/{username}/followers")
    ResponseEntity<PageResult<Map<String, Object>>> followers(@PathVariable String username, PageQuery page,
            @AuthenticationPrincipal Jwt jwt) {
        Visit visit = openProfile(username, viewer(jwt));
        return people(paged(() -> followsView.followers(visit.profile().owner(), page)));
    }

    /** SOC-08: whom they follow, newest first. */
    @GetMapping("/v1/users/{username}/following")
    ResponseEntity<PageResult<Map<String, Object>>> following(@PathVariable String username, PageQuery page,
            @AuthenticationPrincipal Jwt jwt) {
        Visit visit = openProfile(username, viewer(jwt));
        return people(paged(() -> followsView.following(visit.profile().owner(), page)));
    }

    private ResponseEntity<PageResult<Map<String, Object>>> people(PageResult<FollowsView.Person> rows) {
        Map<UUID, Profile> refs = profiles(rows.data().stream().map(FollowsView.Person::id)
            .collect(Collectors.toSet()));
        List<Map<String, Object>> data = rows.data().stream().map((p) -> refs.get(p.id()))
            .filter(java.util.Objects::nonNull)
            .map(ProfileJson::ref)
            .toList();
        return ResponseEntity.ok().cacheControl(NO_STORE).body(new PageResult<>(data, rows.page()));
    }

    /** SOC-02: public builds, newest first; all of them for the owner. */
    @GetMapping("/v1/users/{username}/builds")
    ResponseEntity<PageResult<Map<String, Object>>> builds(@PathVariable String username, PageQuery page,
            @AuthenticationPrincipal Jwt jwt) {
        UUID viewer = viewer(jwt);
        Visit visit = open(username, viewer, PublicTabs.Tab.BUILDS);
        Map<String, Object> owner = ProfileJson.ref(visit.profile());
        PageResult<BuildSummary> rows = paged(() -> builds.page(visit.profile().owner(), visit.own(), page));
        Set<UUID> liked = likesView.likedAmong(viewer, rows.data().stream().map(BuildSummary::id).toList());
        return ResponseEntity.ok().cacheControl(NO_STORE)
            .body(rows.map((b) -> withLiked(BuildViews.build(b, owner, null), viewer, liked, b)));
    }

    /**
     * SOC-11 (US-20): the community gallery, each build with its author. A build
     * whose author has no profile yet has nothing to link to, so it is left out.
     */
    @GetMapping("/v1/community/builds")
    ResponseEntity<PageResult<Map<String, Object>>> gallery(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "featured") String filter,
            PageQuery page, @AuthenticationPrincipal Jwt jwt) {
        UUID viewer = viewer(jwt);
        CommunityGallery.Filter which = CommunityGallery.Filter.from(filter);
        if (which == null) {
            throw ApiProblem.of(ProblemTypes.BAD_REQUEST, "invalid_filter",
                    "filter is featured, new or popular");
        }
        PageResult<BuildSummary> rows = paged(() -> gallery.page(which, page));
        return ResponseEntity.ok().cacheControl(NO_STORE)
            .body(new PageResult<>(withAuthors(rows.data(), viewer), rows.page()));
    }

    /** SOC-03 (US-21): builds they liked, newest like first, each with its author. */
    @GetMapping("/v1/users/{username}/likes")
    ResponseEntity<PageResult<Map<String, Object>>> likes(@PathVariable String username, PageQuery page,
            @AuthenticationPrincipal Jwt jwt) {
        UUID viewer = viewer(jwt);
        Visit visit = open(username, viewer, PublicTabs.Tab.LIKED);
        PageResult<LikesView.Liked> rows = paged(() -> likesView.page(visit.profile().owner(), page));
        List<BuildSummary> shown = builds.visible(rows.data().stream().map(LikesView.Liked::buildId).toList(),
                viewer);
        return ResponseEntity.ok().cacheControl(NO_STORE).body(new PageResult<>(withAuthors(shown, viewer),
                rows.page()));
    }

    /** SOC-09 (US-21): like a build; again is fine. */
    @PutMapping("/v1/me/likes/{build_id}")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Void> like(@PathVariable("build_id") String buildId, @AuthenticationPrincipal Jwt jwt) {
        UUID id = parseId(buildId).orElseThrow(() -> ApiProblem.of(ProblemTypes.NOT_FOUND, "build_not_found",
                "Build not found"));
        likeBuilds.like(viewer(jwt), id);
        return ResponseEntity.noContent().build();
    }

    /** SOC-09 (US-21): unlike; a build never liked is fine too. */
    @DeleteMapping("/v1/me/likes/{build_id}")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Void> unlike(@PathVariable("build_id") String buildId, @AuthenticationPrincipal Jwt jwt) {
        parseId(buildId).ifPresent((id) -> likeBuilds.unlike(viewer(jwt), id));
        return ResponseEntity.noContent().build();
    }

    /** Builds with their authors' UserRefs; one whose author has no profile is left out. */
    private List<Map<String, Object>> withAuthors(List<BuildSummary> rows, UUID viewer) {
        Set<UUID> owners = new HashSet<>();
        rows.forEach((b) -> owners.add(b.ownerId()));
        Map<UUID, Profile> authors = profiles(owners);
        Set<UUID> liked = likesView.likedAmong(viewer, rows.stream().map(BuildSummary::id).toList());
        return rows.stream()
            .filter((b) -> authors.containsKey(b.ownerId()))
            .map((b) -> withLiked(BuildViews.build(b, ProfileJson.ref(authors.get(b.ownerId())), null), viewer,
                    liked, b))
            .toList();
    }

    /** {@code liked} says whether the signed-in viewer likes the build (US-21); guests get none. */
    private static Map<String, Object> withLiked(Map<String, Object> view, UUID viewer, Set<UUID> liked,
            BuildSummary b) {
        if (viewer != null) {
            view.put("liked", liked.contains(b.id()));
        }
        return view;
    }

    /** SOC-04: public collections, newest first; private ones too for the owner. */
    @GetMapping("/v1/users/{username}/collections")
    ResponseEntity<PageResult<Map<String, Object>>> collections(@PathVariable String username, PageQuery page,
            @AuthenticationPrincipal Jwt jwt) {
        UUID viewer = viewer(jwt);
        Visit visit = open(username, viewer, PublicTabs.Tab.COLLECTIONS);
        PageResult<CollectionsView.Row> rows = paged(
                () -> collections.ofOwner(visit.profile().owner(), visit.own(), page));
        Function<CollectionsView.Row, Map<String, Object>> view = collectionViews(rows.data(), viewer);
        return ResponseEntity.ok().cacheControl(NO_STORE).body(rows.map(view));
    }

    /** SOC-05: one collection with its builds and switches; a private one for its owner only. */
    @GetMapping("/v1/collections/{id}")
    ResponseEntity<Map<String, Object>> collection(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        UUID viewer = viewer(jwt);
        CollectionsView.Row row = parseId(id).flatMap((uuid) -> collections.get(uuid, viewer))
            .filter((r) -> r.ownerId().equals(viewer) || viewProfiles.owner(r.ownerId())
                .map((p) -> !restricted(p, viewer))
                .orElse(false))
            .orElseThrow(PeopleController::collectionNotFound);
        return ResponseEntity.ok().cacheControl(NO_STORE).eTag(ETags.of(row.version()))
            .body(collectionViews(List.of(row), viewer).apply(row));
    }

    /**
     * SOC-10 (US-22): a new collection, private unless asked. A replay of the
     * same Idempotency-Key within 24 h answers as the first request did.
     */
    @PostMapping(path = "/v1/me/collections", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<String> createCollection(@RequestBody JsonNode body,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal Jwt jwt) {
        UUID owner = viewer(jwt);
        if (body == null || !body.isObject()) {
            throw ApiProblem.of(ProblemTypes.BAD_REQUEST, "invalid_body", "Send a JSON object");
        }
        Stored result = idempotencyKeys.execute("collections:" + owner, idempotencyKey,
                IdempotencyKeys.hash(json.writeValueAsString(body)), () -> {
                    UUID id = keepCollections.create(owner, new CollectionFields(text(body, "name"),
                            text(body, "description"), body.has("visibility") ? text(body, "visibility") : "private"));
                    return new Stored(201, "/v1/collections/" + id, json.writeValueAsString(ownCollection(id, owner)));
                });
        return ResponseEntity.status(result.status()).cacheControl(NO_STORE).contentType(MediaType.APPLICATION_JSON)
            .location(java.net.URI.create(result.location())).body(result.body());
    }

    /** SOC-10: rename, describe or change visibility, as a JSON Merge Patch with If-Match. */
    @PatchMapping(path = "/v1/collections/{id}", consumes = "application/merge-patch+json")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Map<String, Object>> editCollection(@PathVariable String id, @RequestBody JsonNode patch,
            @RequestHeader(name = "If-Match", required = false) String ifMatch, @AuthenticationPrincipal Jwt jwt) {
        UUID owner = viewer(jwt);
        UUID collection = parseId(id).orElseThrow(PeopleController::collectionNotFound);
        if (patch == null || !patch.isObject()) {
            throw ApiProblem.of(ProblemTypes.BAD_REQUEST, "invalid_body", "Send a JSON Merge Patch object");
        }
        keepCollections.edit(owner, collection, (version) -> IfMatch.check(ifMatch, ETags.of(version)),
                (now) -> new CollectionFields(patch.has("name") ? text(patch, "name") : now.name(),
                        patch.has("description") ? text(patch, "description") : now.description(),
                        patch.has("visibility") ? text(patch, "visibility") : now.visibility()));
        CollectionsView.Row row = collections.get(collection, owner).orElseThrow(PeopleController::collectionNotFound);
        return ResponseEntity.ok().cacheControl(NO_STORE).eTag(ETags.of(row.version()))
            .body(collectionViews(List.of(row), owner).apply(row));
    }

    /** SOC-10: delete a collection with its items. */
    @DeleteMapping("/v1/collections/{id}")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Void> deleteCollection(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        UUID collection = parseId(id).orElseThrow(PeopleController::collectionNotFound);
        keepCollections.delete(viewer(jwt), collection);
        return ResponseEntity.noContent().build();
    }

    /** SOC-10: add a build (targetId is its id) or a switch (targetId is its slug). */
    @PostMapping(path = "/v1/collections/{id}/items", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Map<String, Object>> addItem(@PathVariable String id, @RequestBody JsonNode body,
            @AuthenticationPrincipal Jwt jwt) {
        UUID owner = viewer(jwt);
        UUID collection = parseId(id).orElseThrow(PeopleController::collectionNotFound);
        String kind = body == null ? null : text(body, "kind");
        app.keylab.community.domain.Collections.Kind which = "build".equals(kind) ? app.keylab.community.domain.Collections.Kind.BUILD
                : "switch".equals(kind) ? app.keylab.community.domain.Collections.Kind.SWITCH : null;
        if (which == null) {
            throw ApiProblem.validation(List.of(new app.keylab.shared.problem.FieldError("/kind", "invalid",
                    "kind is build or switch")));
        }
        UUID item = keepCollections.add(owner, collection, which, text(body, "targetId"));
        return ResponseEntity.created(java.net.URI.create("/v1/collections/" + collection + "/items/" + item))
            .cacheControl(NO_STORE)
            .body(ownCollection(collection, owner));
    }

    /** SOC-10: take an item out; one that is gone already is fine. */
    @DeleteMapping("/v1/collections/{id}/items/{item_id}")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Void> removeItem(@PathVariable String id, @PathVariable("item_id") String itemId,
            @AuthenticationPrincipal Jwt jwt) {
        UUID collection = parseId(id).orElseThrow(PeopleController::collectionNotFound);
        UUID owner = viewer(jwt);
        parseId(itemId).ifPresentOrElse((item) -> keepCollections.remove(owner, collection, item),
                () -> keepCollections.remove(owner, collection, new UUID(0, 0)));
        return ResponseEntity.noContent().build();
    }

    /** SOC-12 (US-23): report a build or a profile; it lands in the moderation queue once. */
    @PostMapping(path = "/v1/reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Map<String, Object>> report(@RequestBody JsonNode body, @AuthenticationPrincipal Jwt jwt) {
        if (body == null || !body.isObject()) {
            throw ApiProblem.of(ProblemTypes.BAD_REQUEST, "invalid_body", "Send a JSON object");
        }
        blockAndReport.report(viewer(jwt), text(body, "targetType"), text(body, "targetId"), text(body, "reason"),
                text(body, "note"));
        return ResponseEntity.accepted().cacheControl(NO_STORE).body(Map.of("status", "received"));
    }

    /** SOC-13 (US-23): block someone; again is fine. */
    @PutMapping("/v1/me/blocks/{username}")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Void> block(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        blockAndReport.block(viewer(jwt), username);
        return ResponseEntity.noContent().build();
    }

    /** SOC-13: unblock; someone not blocked is fine too. */
    @DeleteMapping("/v1/me/blocks/{username}")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<Void> unblock(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        blockAndReport.unblock(viewer(jwt), username);
        return ResponseEntity.noContent().build();
    }

    /** SOC-13: the people I blocked, newest first. */
    @GetMapping("/v1/me/blocks")
    @PreAuthorize("hasRole('" + Roles.USER + "')")
    ResponseEntity<PageResult<Map<String, Object>>> blocks(PageQuery page, @AuthenticationPrincipal Jwt jwt) {
        PageResult<BlocksView.Blocked> rows = paged(() -> blocksView.page(viewer(jwt), page));
        Map<UUID, Profile> refs = profiles(new HashSet<>(rows.data().stream().map(BlocksView.Blocked::user).toList()));
        List<Map<String, Object>> data = rows.data().stream()
            .filter((b) -> refs.containsKey(b.user()))
            .map((b) -> ProfileJson.ref(refs.get(b.user())))
            .toList();
        return ResponseEntity.ok().cacheControl(NO_STORE).body(new PageResult<>(data, rows.page()));
    }

    private Map<String, Object> ownCollection(UUID id, UUID owner) {
        CollectionsView.Row row = collections.get(id, owner).orElseThrow(PeopleController::collectionNotFound);
        return collectionViews(List.of(row), owner).apply(row);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.isString() ? value.asString() : value.toString();
    }

    /** SOC-06: the timeline, newest first. Entries whose target the viewer may no longer see drop out. */
    @GetMapping("/v1/users/{username}/activity")
    ResponseEntity<PageResult<Map<String, Object>>> activity(@PathVariable String username, PageQuery page,
            @AuthenticationPrincipal Jwt jwt) {
        UUID viewer = viewer(jwt);
        Visit visit = open(username, viewer, PublicTabs.Tab.ACTIVITY);
        PageResult<ActivityFeed.Entry> rows = paged(() -> activity.of(visit.profile().owner(), page));
        List<UUID> buildIds = rows.data().stream().filter((e) -> e.targetType().equals("build"))
            .map((e) -> UUID.fromString(e.targetId())).toList();
        Map<UUID, BuildSummary> shown = builds.visible(buildIds, viewer).stream()
            .collect(Collectors.toMap(BuildSummary::id, Function.identity()));
        Set<UUID> people = new HashSet<>();
        rows.data().stream().filter((e) -> e.targetType().equals("user"))
            .forEach((e) -> people.add(UUID.fromString(e.targetId())));
        Map<UUID, Profile> refs = profiles(people);
        Map<String, Object> actor = ProfileJson.ref(visit.profile());
        List<Map<String, Object>> data = new ArrayList<>();
        for (ActivityFeed.Entry e : rows.data()) {
            Map<String, Object> target = target(e, shown, refs);
            if (target == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", e.id());
            item.put("kind", e.kind());
            item.put("at", e.at());
            item.put("actor", actor);
            item.put("target", target);
            data.add(item);
        }
        return ResponseEntity.ok().cacheControl(NO_STORE).body(new PageResult<>(data, rows.page()));
    }

    private static Map<String, Object> target(ActivityFeed.Entry e, Map<UUID, BuildSummary> builds,
            Map<UUID, Profile> people) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("type", e.targetType());
        t.put("id", e.targetId());
        switch (e.targetType()) {
            case "build" -> {
                BuildSummary b = builds.get(UUID.fromString(e.targetId()));
                if (b == null) {
                    return null;
                }
                t.put("label", b.name());
                t.put("href", "/keylab/b/" + b.id());
            }
            case "user" -> {
                Profile p = people.get(UUID.fromString(e.targetId()));
                if (p == null) {
                    return null;
                }
                t.put("label", "@" + p.fields().username());
                t.put("href", "/keylab/u/" + p.fields().username());
            }
            default -> t.put("label", e.targetId());
        }
        return t;
    }

    /** Collections as the {@code Collection} schema, with their items' builds and switches read in one go. */
    private Function<CollectionsView.Row, Map<String, Object>> collectionViews(List<CollectionsView.Row> rows,
            UUID viewer) {
        Map<UUID, BuildSummary> shown = builds.visible(CollectionsView.buildIds(rows), viewer).stream()
            .collect(Collectors.toMap(BuildSummary::id, Function.identity()));
        Map<String, Map<String, Object>> switches = overview.switchCards(CollectionsView.switchSlugs(rows));
        Set<UUID> owners = new HashSet<>();
        rows.forEach((r) -> owners.add(r.ownerId()));
        shown.values().forEach((b) -> owners.add(b.ownerId()));
        Map<UUID, Profile> refs = profiles(owners);
        return (r) -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", r.id());
            out.put("name", r.name());
            out.put("description", r.description());
            out.put("visibility", r.visibility());
            Profile owner = refs.get(r.ownerId());
            out.put("owner", owner == null ? null : ProfileJson.ref(owner));
            out.put("itemCount", r.itemCount());
            List<Map<String, Object>> items = new ArrayList<>();
            for (CollectionsView.Item i : r.items()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", i.id());
                if (i.buildId() != null) {
                    BuildSummary b = shown.get(i.buildId());
                    if (b == null) {
                        continue;
                    }
                    Profile bo = refs.get(b.ownerId());
                    item.put("kind", "build");
                    item.put("build", BuildViews.build(b, bo == null ? null : ProfileJson.ref(bo), null));
                }
                else {
                    Map<String, Object> sw = switches.get(i.switchSlug());
                    if (sw == null) {
                        continue;
                    }
                    item.put("kind", "switch");
                    item.put("switch", sw);
                }
                items.add(item);
            }
            out.put("items", items);
            out.put("createdAt", r.createdAt());
            out.put("updatedAt", r.updatedAt());
            out.put("version", r.version());
            return out;
        };
    }

    private Map<UUID, Profile> profiles(Set<UUID> owners) {
        return viewProfiles.owners(owners).stream().collect(Collectors.toMap(Profile::owner, Function.identity()));
    }

    private boolean restricted(Profile owner, UUID viewer) {
        return viewProfiles.visit(owner.fields().username(), viewer).map(Visit::restricted).orElse(true);
    }

    private Visit visit(String username, UUID viewer) {
        return viewProfiles.visit(username, viewer).orElseThrow(() -> ApiProblem.of(ProblemTypes.NOT_FOUND,
                "user_not_found", "User not found", "There is no one with this username."));
    }

    /** The profile, when it is not restricted for the viewer. */
    private Visit openProfile(String username, UUID viewer) {
        Visit visit = visit(username, viewer);
        if (visit.restricted()) {
            throw ApiProblem.of(ProblemTypes.FORBIDDEN, "profile_private", "This profile is private",
                    "Only people its owner approves can see it.");
        }
        return visit;
    }

    /** The profile, when the viewer may open this tab of it. */
    private Visit open(String username, UUID viewer, PublicTabs.Tab tab) {
        Visit visit = openProfile(username, viewer);
        if (!visit.mayOpen(tab)) {
            throw ApiProblem.of(ProblemTypes.FORBIDDEN, "tab_private", "This tab is private",
                    "Its owner keeps it to themselves.");
        }
        return visit;
    }

    private static <T> T paged(java.util.function.Supplier<T> read) {
        try {
            return read.get();
        }
        catch (IllegalArgumentException ex) {
            throw ApiProblem.of(ProblemTypes.BAD_REQUEST, "invalid_page_token",
                    "page_token is not a token from a previous page");
        }
    }

    private static java.util.Optional<UUID> parseId(String id) {
        try {
            return java.util.Optional.of(UUID.fromString(id));
        }
        catch (IllegalArgumentException ex) {
            return java.util.Optional.empty();
        }
    }

    private static ApiProblem collectionNotFound() {
        return ApiProblem.of(ProblemTypes.NOT_FOUND, "collection_not_found", "Collection not found",
                "It is private, was deleted, or the link is wrong.");
    }

    private static UUID viewer(Jwt jwt) {
        return jwt == null ? null : UserId.of(jwt).value();
    }
}
