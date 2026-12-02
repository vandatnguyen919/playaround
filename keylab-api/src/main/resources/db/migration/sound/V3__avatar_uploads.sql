-- US-25 (ME-04): a member's avatar arrives as a presigned upload too. Only
-- the member who asked for the ticket may use it (created_by is their id).
ALTER TABLE uploads DROP CONSTRAINT uploads_purpose_check;
ALTER TABLE uploads ADD CONSTRAINT uploads_purpose_check CHECK (purpose IN ('sound', 'switch_photo', 'avatar'));
