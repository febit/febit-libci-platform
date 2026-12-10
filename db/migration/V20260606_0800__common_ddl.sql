CREATE SCHEMA IF NOT EXISTS "common";
SET search_path TO "common";

-- IMMUTABLE wrapper: UUIDv7's embedded millisecond must equal
-- created_at truncated to milliseconds.
CREATE FUNCTION uuidv7_matches_created_at(p_id UUID, p_created_at TIMESTAMPTZ)
  RETURNS BOOLEAN
  LANGUAGE SQL IMMUTABLE STRICT PARALLEL SAFE AS
$$
SELECT ('x' || substr(p_id::TEXT, 1, 8) || substr(p_id::TEXT, 10, 4))::BIT(48)::BIGINT
     = floor(extract(epoch FROM p_created_at) * 1000)::BIGINT;
$$;
