-- US-25 (ME-04, ME-05): an uploaded avatar with its crop, or none (initials on
-- avatar_color). The image itself is stored by the sound module, which owns
-- uploads; the profile keeps its URL, the upload it came from and the crop.
ALTER TABLE profiles
  ADD COLUMN avatar_url       TEXT,
  ADD COLUMN avatar_upload_id UUID,
  ADD COLUMN avatar_crop_x    INT CHECK (avatar_crop_x >= 0),
  ADD COLUMN avatar_crop_y    INT CHECK (avatar_crop_y >= 0),
  ADD COLUMN avatar_crop_size INT CHECK (avatar_crop_size >= 400),
  ADD CONSTRAINT profiles_avatar_whole CHECK (
    (avatar_url IS NULL) = (avatar_upload_id IS NULL)
    AND (avatar_url IS NULL) = (avatar_crop_size IS NULL));
