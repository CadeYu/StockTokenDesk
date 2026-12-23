CREATE TABLE asset_presentation_review_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    previous_status VARCHAR(32) CHARACTER SET ascii NULL,
    next_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    reviewer VARCHAR(128) CHARACTER SET ascii NOT NULL,
    reason VARCHAR(512) NOT NULL,
    occurred_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_asset_presentation_review_event_identity (chain_id, contract_address, occurred_at, id),
    CHECK (chain_id > 0),
    CHECK (previous_status IS NULL OR previous_status IN ('DRAFT', 'APPROVED', 'REJECTED', 'RETIRED')),
    CHECK (next_status IN ('DRAFT', 'APPROVED', 'REJECTED', 'RETIRED')),
    CONSTRAINT fk_asset_presentation_review_event_presentation
        FOREIGN KEY (chain_id, contract_address)
        REFERENCES asset_presentation (chain_id, contract_address)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO asset_presentation_review_event
(chain_id, contract_address, previous_status, next_status, reviewer, reason, occurred_at)
SELECT chain_id, contract_address, NULL, review_status, COALESCE(reviewed_by, 'migration-v10'),
       'Backfilled from the existing approved presentation state.',
       COALESCE(reviewed_at, updated_at)
FROM asset_presentation;
