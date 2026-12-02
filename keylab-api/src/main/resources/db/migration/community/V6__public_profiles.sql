-- US-17: what visitors see of a profile (SOC-01 to SOC-06).
--
-- private: only the owner (and, from US-18, approved followers) sees more
-- than the header. Settings → Privacy (US-29, ACC-01) will set it.
ALTER TABLE profiles ADD COLUMN private BOOLEAN NOT NULL DEFAULT false;

-- Collections (SOC-04, SOC-05 read; US-22 adds SOC-10 to write them). An
-- item is a build (by id, no foreign key across schemas) or a switch (by slug).
CREATE TABLE collections
(
  id          UUID PRIMARY KEY,
  owner_id    UUID        NOT NULL,
  name        TEXT        NOT NULL CHECK (char_length(name) BETWEEN 1 AND 60),
  description TEXT        CHECK (char_length(description) <= 160),
  visibility  TEXT        NOT NULL DEFAULT 'private' CHECK (visibility IN ('public', 'private')),
  created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  version     BIGINT      NOT NULL DEFAULT 0
);

CREATE INDEX collections_owner_idx ON collections (owner_id, created_at DESC, id DESC);

CREATE TABLE collection_items
(
  id            UUID PRIMARY KEY,
  collection_id UUID NOT NULL REFERENCES collections (id) ON DELETE CASCADE,
  build_id      UUID,
  switch_slug   TEXT,
  added_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  CONSTRAINT collection_items_one_kind CHECK ((build_id IS NULL) <> (switch_slug IS NULL))
);

CREATE UNIQUE INDEX collection_items_build ON collection_items (collection_id, build_id) WHERE build_id IS NOT NULL;
CREATE UNIQUE INDEX collection_items_switch ON collection_items (collection_id, switch_slug) WHERE switch_slug IS NOT NULL;
CREATE INDEX collection_items_by_build ON collection_items (build_id) WHERE build_id IS NOT NULL;

-- The activity timeline (SOC-06): what a member did, newest first. Written
-- from events (BuildPublished now; follows, likes and collections with their
-- stories). Targets are ids; names are read when the timeline is shown, so a
-- build that went private or was deleted drops out.
CREATE TABLE activity
(
  id          UUID PRIMARY KEY,
  actor_id    UUID NOT NULL,
  kind        TEXT NOT NULL CHECK (kind IN ('published', 'tried', 'followed', 'liked', 'badge', 'collection')),
  target_type TEXT NOT NULL CHECK (target_type IN ('build', 'switch', 'user', 'collection', 'badge')),
  target_id   TEXT NOT NULL,
  at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX activity_actor_idx ON activity (actor_id, at DESC, id DESC);
-- A build is published once on the timeline, however often it is saved.
CREATE UNIQUE INDEX activity_once ON activity (actor_id, kind, target_type, target_id)
  WHERE kind IN ('published', 'followed', 'liked', 'badge');
