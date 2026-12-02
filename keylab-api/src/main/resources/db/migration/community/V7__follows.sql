-- US-18: who follows whom (SOC-07, SOC-08). Following a private profile
-- is a request until its owner approves it; only active follows count and
-- only they open a private profile.
CREATE TABLE follows
(
  follower_id UUID NOT NULL,
  followee_id UUID NOT NULL,
  status      TEXT NOT NULL CHECK (status IN ('active', 'requested')),
  created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
  PRIMARY KEY (follower_id, followee_id),
  CONSTRAINT follows_not_self CHECK (follower_id <> followee_id)
);

CREATE INDEX follows_followee_idx ON follows (followee_id, status, created_at DESC, follower_id DESC);
CREATE INDEX follows_follower_idx ON follows (follower_id, status, created_at DESC, followee_id DESC);
