ALTER TABLE trip_photos
    ADD COLUMN IF NOT EXISTS storage_key VARCHAR(255);

ALTER TABLE trip_photos
    ADD COLUMN IF NOT EXISTS content_type VARCHAR(255);
