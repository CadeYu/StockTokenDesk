CREATE TABLE financial_metric_observation (
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    metric VARCHAR(32) CHARACTER SET ascii NOT NULL,
    value_decimal VARCHAR(128) CHARACTER SET ascii NOT NULL,
    unit VARCHAR(32) CHARACTER SET ascii NOT NULL,
    period_start DATE NULL,
    period_end DATE NOT NULL,
    fiscal_period VARCHAR(32) CHARACTER SET ascii NULL,
    source_name VARCHAR(128) CHARACTER SET ascii NOT NULL,
    source_url VARCHAR(512) NULL,
    observed_at TIMESTAMP(6) NULL,
    quality_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, contract_address, metric, period_end),
    CHECK (chain_id > 0),
    CHECK (metric IN ('REVENUE', 'NET_INCOME', 'EPS', 'OPERATING_MARGIN')),
    CHECK (quality_status IN ('VERIFIED', 'UNAVAILABLE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
