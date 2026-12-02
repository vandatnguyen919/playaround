-- US-26: the daily driver and which tabs visitors see (ME-02).
-- The pin names a build in schema builds by id only, with no foreign key
-- (modulith-plan.md, rule 1). community clears it when builds announces
-- BuildWithdrawn, and reads only builds that are still public.
ALTER TABLE profiles
  ADD COLUMN daily_driver_build_id UUID,
  ADD COLUMN tab_builds            BOOLEAN NOT NULL DEFAULT true,
  ADD COLUMN tab_liked             BOOLEAN NOT NULL DEFAULT true,
  ADD COLUMN tab_collections       BOOLEAN NOT NULL DEFAULT true,
  ADD COLUMN tab_activity          BOOLEAN NOT NULL DEFAULT true;

CREATE INDEX profiles_daily_driver ON profiles (daily_driver_build_id) WHERE daily_driver_build_id IS NOT NULL;
