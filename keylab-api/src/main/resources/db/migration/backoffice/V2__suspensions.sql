-- US-20 hides suspended members' builds from the community gallery; US-41
-- (ADM-08) suspends and reinstates them. One row while a member is suspended;
-- reinstating deletes it. The user is the Keycloak sub, by id only.
CREATE TABLE suspended_users (
    user_id       UUID        PRIMARY KEY,
    reason        TEXT,
    suspended_by  UUID,
    suspended_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
