-- US-21: one like per member per build (SOC-09). The build is referred to by
-- id only; builds keeps the count in builds.like_count for sorting.
CREATE TABLE likes (
    user_id    UUID        NOT NULL,
    build_id   UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, build_id)
);

-- The Liked tab (SOC-03), newest first, and the count per build.
CREATE INDEX likes_by_member ON likes (user_id, created_at DESC, build_id DESC);
CREATE INDEX likes_by_build ON likes (build_id);
