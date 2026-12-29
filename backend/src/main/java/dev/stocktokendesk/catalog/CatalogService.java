package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class CatalogService {
    private static final int SEARCH_LIMIT = 50;
    private final CatalogDao dao;

    CatalogService(CatalogDao dao) {
        this.dao = dao;
    }

    long publish(RhjSnapshot snapshot) throws SQLException {
        return dao.publish(snapshot);
    }

    Optional<RhjSnapshot> latest() throws SQLException {
        return dao.latest();
    }

    CatalogSearch.Result directory(String query) throws SQLException {
        if (query.isBlank()) return candidates(dao.directory());
        return candidates(dao.search(query.trim().toLowerCase(Locale.ROOT), SEARCH_LIMIT));
    }

    public CatalogSearch.Result token(int chainId, String address) throws SQLException {
        String normalizedAddress = CatalogIdentity.normalizeAddress(address);
        return candidates(dao.token(chainId, normalizedAddress));
    }

    public CatalogSearch.Candidate requireToken(int chainId, String address) throws SQLException {
        CatalogSearch.Result result = token(chainId, address);
        if (result.status() == CatalogSearch.Status.NO_SNAPSHOT) throw CatalogFailures.snapshotUnavailable();
        if (result.status() != CatalogSearch.Status.FOUND || result.candidates().isEmpty()) {
            throw CatalogFailures.unknownToken();
        }
        return result.candidates().getFirst();
    }

    private static CatalogSearch.Result candidates(List<CatalogMapper.Row> rows) {
        if (rows.isEmpty()) return new CatalogSearch.Result(null, CatalogSearch.Status.NO_SNAPSHOT, List.of());
        CatalogMapper.Row first = rows.getFirst();
        if (first.contractAddress() == null) return CatalogSearch.Result.noMatch(first.observedDate());
        List<CatalogSearch.Candidate> candidates = new ArrayList<>();
        for (CatalogMapper.Row row : rows) {
            candidates.add(new CatalogSearch.Candidate(row.chainId(), row.contractAddress(), row.rhjUid(),
                    row.ticker(), row.tokenName(), CatalogSearch.MappingStatus.parse(row.mappingStatus())));
        }
        return new CatalogSearch.Result(first.observedDate(), CatalogSearch.Status.FOUND, candidates);
    }
}
