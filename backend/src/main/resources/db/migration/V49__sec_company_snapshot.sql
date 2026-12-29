CREATE TABLE sec_company_snapshot (
    cik CHAR(10) CHARACTER SET ascii NOT NULL,
    ticker VARCHAR(32) CHARACTER SET ascii NOT NULL,
    exchange_name VARCHAR(64) NOT NULL,
    sic CHAR(4) CHARACTER SET ascii NULL,
    industry VARCHAR(255) NULL,
    website VARCHAR(512) NULL,
    reports JSON NOT NULL,
    observed_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (cik, ticker)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
