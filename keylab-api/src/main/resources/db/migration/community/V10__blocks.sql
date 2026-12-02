-- US-23: people a member blocked (SOC-13). Someone blocked gets 404 on the
-- blocker's profile and lists and cannot follow them; blocking ends any
-- follow between the two.
CREATE TABLE blocks (
    blocker_id UUID        NOT NULL,
    blocked_id UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE INDEX blocks_by_blocker ON blocks (blocker_id, created_at DESC, blocked_id DESC);
CREATE INDEX blocks_by_blocked ON blocks (blocked_id);
