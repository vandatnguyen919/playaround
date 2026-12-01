-- US-23: reports from members (SOC-12) wait here for an editor (ADM-09,
-- US-42). A target is a build (by id) or a profile (by owner id), referred to
-- by id only. One open report per reporter and target: reporting again
-- changes nothing.
CREATE TABLE reports (
    id           UUID        PRIMARY KEY,
    target_type  TEXT        NOT NULL CHECK (target_type IN ('build', 'profile')),
    target_id    UUID        NOT NULL,
    reason       TEXT        NOT NULL CHECK (reason IN ('spam', 'offensive', 'impersonation', 'other')),
    note         TEXT        CHECK (char_length(note) <= 500),
    reporter_id  UUID        NOT NULL,
    status       TEXT        NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'approved', 'hidden')),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX reports_open_once ON reports (reporter_id, target_type, target_id) WHERE status = 'open';
CREATE INDEX reports_queue ON reports (status, created_at);
