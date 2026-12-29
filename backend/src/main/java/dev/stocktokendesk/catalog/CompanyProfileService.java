package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.util.Optional;

final class CompanyProfileService {
    private final CatalogService catalog;
    private final CompanyProfileMapper mapper;

    CompanyProfileService(CatalogService catalog, CompanyProfileMapper mapper) {
        this.catalog = catalog;
        this.mapper = mapper;
    }

    CompanyProfileObservation find(int chainId, String address) throws SQLException {
        return find(catalog.requireToken(chainId, address));
    }

    CompanyProfileObservation find(CatalogSearch.Candidate token) {
        CompanyProfileMapper.Row row = mapper.find(token.chainId(), token.normalizedAddress());
        return row == null ? unavailable(token) : toObservation(row);
    }

    private static CompanyProfileObservation toObservation(CompanyProfileMapper.Row row) {
        return new CompanyProfileObservation(row.chainId(), row.contractAddress(), row.displayName(), row.legalName(),
                row.ticker(), row.exchange(), row.sector(), row.industry(), row.website(), row.source(), row.sourceUrl(),
                Optional.ofNullable(row.observedAt()).map(timestamp -> timestamp.toInstant()).orElse(null),
                row.qualityStatus());
    }

    static CompanyProfileObservation unavailable(CatalogSearch.Candidate token) {
        return new CompanyProfileObservation(token.chainId(), token.contractAddress(), null, null, token.ticker(),
                null, null, null, null, null, null, null, CompanyProfileObservation.QualityStatus.UNAVAILABLE);
    }
}
