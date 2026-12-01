-- US-01: a member's three onboarding answers (ME-06), database-design.md
-- "Accounts and profiles". One row per member, written the first time they
-- finish or skip onboarding, so it shows once per account. A skipped
-- question is null.
CREATE TABLE onboarding
(
  -- The Keycloak sub of the member.
  user_id       UUID PRIMARY KEY,
  experience    TEXT CHECK (experience IN ('new', 'built_one', 'many')),
  sound_profile TEXT CHECK (sound_profile IN ('deep', 'poppy', 'clacky', 'muted')),
  layout        TEXT CHECK (layout IN ('60', '65', '75', 'tkl', 'full')),
  answered_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);
