package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class CompanyProfileService {
    private final CatalogService catalog;
    private final CompanyProfileMapper mapper;

    CompanyProfileService(CatalogService catalog, CompanyProfileMapper mapper) {
        this.catalog = catalog;
        this.mapper = mapper;
    }

    CompanyProfileObservation find(int chainId, String address) throws SQLException {
        CatalogSearch.Result result = catalog.token(chainId, address);
        if (result.status() == CatalogSearch.Status.NO_SNAPSHOT) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog snapshot unavailable");
        }
        if (result.status() == CatalogSearch.Status.NO_MATCH || result.candidates().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown token");
        }
        CatalogSearch.Candidate token = result.candidates().getFirst();
        String normalizedAddress = token.contractAddress().toLowerCase(Locale.ROOT);
        CompanyProfileMapper.Row row = mapper.find(token.chainId(), normalizedAddress);
        return row == null ? unavailable(token) : toObservation(row);
    }

    private static CompanyProfileObservation toObservation(CompanyProfileMapper.Row row) {
        return new CompanyProfileObservation(row.chainId(), row.contractAddress(), row.displayName(), row.legalName(),
                row.ticker(), row.exchange(), row.sector(), row.industry(), row.website(), row.source(), row.sourceUrl(),
                Optional.ofNullable(row.observedAt()).map(timestamp -> timestamp.toInstant()).orElse(null),
                CompanyProfileObservation.QualityStatus.valueOf(row.qualityStatus()));
    }

    private static CompanyProfileObservation unavailable(CatalogSearch.Candidate token) {
        return new CompanyProfileObservation(token.chainId(), token.contractAddress(), null, null, token.ticker(),
                null, null, null, null, null, null, null, CompanyProfileObservation.QualityStatus.UNAVAILABLE);
    }
}
