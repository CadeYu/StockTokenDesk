CREATE TABLE pool_activity_hour (
    chain_id INT NOT NULL,
    protocol VARCHAR(8) CHARACTER SET ascii NOT NULL,
    pool_id VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    token_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    hour_start TIMESTAMP(6) NOT NULL,
    volume_raw VARCHAR(100) CHARACTER SET ascii NOT NULL,
    swap_count INT NOT NULL,
    last_observed_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, protocol, pool_id, hour_start),
    KEY ix_pool_activity_hour_window (chain_id, token_address, hour_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO pool_activity_hour (
    chain_id, protocol, pool_id, token_address, hour_start,
    volume_raw, swap_count, last_observed_at
)
SELECT chain_id, protocol, pool_id, token_address,
       DATE_FORMAT(observed_at, '%Y-%m-%d %H:00:00.000000'),
       CAST(SUM(CAST(settlement_amount_raw AS DECIMAL(65, 0))) AS CHAR),
       COUNT(*), MAX(observed_at)
FROM pool_swap_event
GROUP BY chain_id, protocol, pool_id, token_address,
         DATE_FORMAT(observed_at, '%Y-%m-%d %H:00:00.000000');
