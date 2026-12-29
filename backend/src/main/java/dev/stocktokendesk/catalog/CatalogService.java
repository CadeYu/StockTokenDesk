package dev.stocktokendesk.catalog;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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
        return dao.publish(snapshot, fingerprint(snapshot));
    }

    Optional<RhjSnapshot> latest() throws SQLException {
        return dao.latest();
    }

    CatalogSearch.Result directory(String query) throws SQLException {
        if (query.isBlank()) return candidates(dao.directory());
        return candidates(dao.search(query.trim().toLowerCase(Locale.ROOT), SEARCH_LIMIT));
    }

    public CatalogSearch.Result token(int chainId, String address) throws SQLException {
        return candidates(dao.token(chainId, address));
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

    private static byte[] fingerprint(RhjSnapshot snapshot) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance(CatalogHashAlgorithms.SHA_256);
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
        append(digest, snapshot.observedDate().toString());
        List<RhjSnapshot.Token> tokens = new ArrayList<>(snapshot.tokens());
        tokens.sort((left, right) -> {
            int chainComparison = Integer.compare(left.chainId(), right.chainId());
            return chainComparison != 0 ? chainComparison : left.contractAddress().compareTo(right.contractAddress());
        });
        for (RhjSnapshot.Token token : tokens) {
                    append(digest, Integer.toString(token.chainId()));
                    append(digest, token.contractAddress());
                    append(digest, token.rhjUid());
                    append(digest, token.ticker());
                    append(digest, token.tokenName());
        }
        return digest.digest();
    }

    private static void append(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }
}
