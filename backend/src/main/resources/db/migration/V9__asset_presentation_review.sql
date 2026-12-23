ALTER TABLE asset_presentation
    ADD COLUMN source_name VARCHAR(128) CHARACTER SET ascii NOT NULL DEFAULT 'PROJECT_CURATED',
    ADD COLUMN source_url VARCHAR(512) NULL,
    ADD COLUMN review_status VARCHAR(32) CHARACTER SET ascii NOT NULL DEFAULT 'APPROVED',
    ADD COLUMN reviewed_at TIMESTAMP(6) NULL,
    ADD COLUMN reviewed_by VARCHAR(128) CHARACTER SET ascii NULL,
    ADD CONSTRAINT chk_asset_presentation_review_status
        CHECK (review_status IN ('DRAFT', 'APPROVED', 'REJECTED', 'RETIRED'));

UPDATE asset_presentation
SET reviewed_at = COALESCE(reviewed_at, updated_at),
    reviewed_by = COALESCE(reviewed_by, 'migration-v9')
WHERE review_status = 'APPROVED';
