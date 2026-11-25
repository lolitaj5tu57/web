-- NULL location means no shared GPS: resolve the user's current city centre from bios/cities.
-- Keeping the fallback derived means changing city cannot leave stale centre coordinates.
CREATE TABLE user_locations (
    user_id bigint PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    location geography(Point, 4326),
    max_radius_km integer NOT NULL DEFAULT 25,
    CONSTRAINT user_locations_radius_valid CHECK (max_radius_km BETWEEN 5 AND 200),
    CONSTRAINT user_locations_point_valid CHECK (
        location IS NULL OR (
            NOT ST_IsEmpty(location::geometry)
            AND ST_X(location::geometry) BETWEEN -180 AND 180
            AND ST_Y(location::geometry) BETWEEN -90 AND 90
        )
    )
);

CREATE INDEX user_locations_location_gix ON user_locations USING GIST (location);

INSERT INTO user_locations (user_id) SELECT id FROM users;
