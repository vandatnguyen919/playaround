-- US-24: a member's profile (ME-01 header fields, ME-02, ME-03),
-- database-design.md "Accounts". One row per member, made the first time
-- the member's profile is read, from the Keycloak name and username.
-- Daily driver, public tabs (US-26) and the avatar image (US-25) arrive with
-- their stories.
CREATE TABLE profiles
(
  -- The Keycloak sub of the member.
  user_id      UUID PRIMARY KEY,
  -- The public handle, also the profile link. Lowercase only, so a plain
  -- unique index is case-insensitive in effect.
  username     TEXT NOT NULL CHECK (username ~ '^[a-z0-9._]{3,20}$'),
  display_name TEXT NOT NULL CHECK (char_length(display_name) BETWEEN 1 AND 40),
  bio          TEXT NOT NULL DEFAULT '' CHECK (char_length(bio) <= 160),
  location     TEXT NOT NULL DEFAULT '' CHECK (char_length(location) <= 40),
  website      TEXT,
  youtube      TEXT,
  instagram    TEXT,
  discord      TEXT,
  avatar_color TEXT NOT NULL DEFAULT '#FFD24D' CHECK (avatar_color ~ '^#[0-9A-F]{6}$'),
  joined_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  updated_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  -- Row version: the ETag of GET /v1/me, checked by If-Match on PATCH.
  version      BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX profiles_username ON profiles (username);
