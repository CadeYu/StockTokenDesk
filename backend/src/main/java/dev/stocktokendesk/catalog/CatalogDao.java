package dev.stocktokendesk.catalog;

import javax.sql.DataSource;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

final class CatalogDao {
    private static final int INSERT_BATCH_SIZE = 256;
    private final CatalogMapper mapper;
    private final TransactionTemplate transactions;

    CatalogDao(SqlSessionFactory factory) {
        mapper = new SqlSessionTemplate(factory).getMapper(CatalogMapper.class);
        DataSource dataSource = factory.getConfiguration().getEnvironment().getDataSource();
        transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    long publish(RhjSnapshot snapshot) throws SQLException {
        CatalogMapper.Header header = new CatalogMapper.Header(snapshot.observedDate(), CatalogHashes.fingerprint(snapshot));
        return database(() -> transactions.execute(status -> {
            try {
                mapper.insert(header);
            } catch (DuplicateKeyException duplicate) {
                // Only a header collision can be a replay. Entry collisions must roll back publication.
                Long existing = mapper.publishedId(header.fingerprint);
                if (existing == null) throw duplicate;
                return existing;
            }
            List<RhjSnapshot.Token> tokens = snapshot.tokens();
            for (int start = 0; start < tokens.size(); start += INSERT_BATCH_SIZE) {
                mapper.insertEntries(header.id, start, tokens.subList(start, Math.min(start + INSERT_BATCH_SIZE, tokens.size())));
            }
            return header.id;
        }));
    }

    List<CatalogMapper.Row> search(String term, int limit) throws SQLException {
        return database(() -> mapper.search(term, limit));
    }

    List<CatalogMapper.Row> directory() throws SQLException {
        return database(mapper::directory);
    }

    List<CatalogMapper.Row> token(int chainId, String address) throws SQLException {
        return database(() -> mapper.token(chainId, address));
    }

    Optional<RhjSnapshot> latest() throws SQLException {
        List<CatalogMapper.Row> rows = database(mapper::latest);
        if (rows.isEmpty()) return Optional.empty();
        List<RhjSnapshot.Token> tokens = new java.util.ArrayList<>();
        for (CatalogMapper.Row row : rows) {
            if (row.contractAddress() != null) {
                tokens.add(new RhjSnapshot.Token(row.chainId(), row.contractAddress(), row.rhjUid(),
                        row.ticker(), row.tokenName()));
            }
        }
        return Optional.of(new RhjSnapshot(rows.getFirst().observedDate(), tokens));
    }

    private static <T> T database(Supplier<T> operation) throws SQLException {
        try {
            return operation.get();
        } catch (DataAccessException | TransactionException failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException sql) throw sql;
            }
            throw new SQLException(CatalogMessages.STORAGE_OPERATION_FAILED, failure);
        }
    }
}
