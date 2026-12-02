-- US-19: "Let people try my setup" (Settings → Privacy writes it with US-29).
-- When off, visitors get no Try their setup button on the profile.
ALTER TABLE profiles ADD COLUMN allow_try_setup BOOLEAN NOT NULL DEFAULT true;
