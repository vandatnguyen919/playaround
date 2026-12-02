-- US-20 reads the four featured slots of the community gallery (SOC-11);
-- US-42 (ADM-10) lets editors fill and order them. A build is referred to by
-- id only: no foreign key into the builds schema.
CREATE TABLE featured_slots (
    slot       SMALLINT    PRIMARY KEY CHECK (slot BETWEEN 1 AND 4),
    build_id   UUID        NOT NULL UNIQUE,
    set_by     UUID,
    set_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
