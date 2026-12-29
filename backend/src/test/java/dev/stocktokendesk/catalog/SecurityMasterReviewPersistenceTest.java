package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class SecurityMasterReviewPersistenceTest {
    @Test
    void batchApprovalsKeepHistoriesSeparateAndSkipPublishedCandidates() throws Exception {
        String schema = "review_batch_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = database().getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                insertCandidate(target);
                insertEtfCandidate(target);
                insertFundIdentity(target, "REVIEW_REQUIRED");
                SqlSessionFactory factory = MapperSessions.factory(target);
                QueryCounter queries = new QueryCounter();
                factory.getConfiguration().addInterceptor(queries);
                SecurityMasterReviewService service = service(target, factory);
                assertEquals(new SecurityMasterReviewBatchReport(1, 1, 1), service.approveSecExactMatches());
                assertEquals(new SecurityMasterReviewBatchReport(0, 0, 2), service.approveSecExactMatches());
                queries.count = 0;
                List<SecurityMasterReview> queue = service.queue();
                assertEquals(2, queries.count);
                assertEquals(2, queue.size());
                assertEquals(service.find(4663, etfAddress()), queue.getFirst());
                assertEquals(List.of(), queue.getFirst().events());
                assertEquals(service.find(4663, address()), queue.getLast());
                assertEquals(1, queue.getLast().events().size());

                SecurityFundReviewEvidence evidence = new SecurityFundReviewEvidence("soxx", "0001100663",
                        "iShares Trust", "iShares Semiconductor ETF", List.of("https://www.sec.gov/"));
                assertEquals(new SecurityMasterReviewBatchReport(1, 1, 0),
                        service.approveEtfFundIdentities(List.of(evidence)));
                assertEquals(new SecurityMasterReviewBatchReport(0, 0, 1),
                        service.approveEtfFundIdentities(List.of(evidence)));
                for (SecurityMasterReview review : service.queue()) {
                    assertEquals(service.find(review.chainId(), review.contractAddress()), review);
                    assertEquals(1, review.events().size());
                }
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    @Test
    void approvalPublishesSecurityAndCompanyProfileAtomically() throws Exception {
        MysqlDataSource server = database();
        String schema = "f167a2_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                insertCandidate(target);
                SqlSessionFactory factory = MapperSessions.factory(target);
                SecurityMasterReviewMapper reviewMapper = new org.mybatis.spring.SqlSessionTemplate(factory)
                        .getMapper(SecurityMasterReviewMapper.class);
                SecurityMasterMapper securityMasterMapper = new org.mybatis.spring.SqlSessionTemplate(factory)
                        .getMapper(SecurityMasterMapper.class);
                CompanyProfileMapper companyProfileMapper = new org.mybatis.spring.SqlSessionTemplate(factory)
                        .getMapper(CompanyProfileMapper.class);
                SecurityFundIdentityMapper fundIdentityMapper = new org.mybatis.spring.SqlSessionTemplate(factory)
                        .getMapper(SecurityFundIdentityMapper.class);
                SecurityMasterReviewService service = new SecurityMasterReviewService(reviewMapper, securityMasterMapper,
                        companyProfileMapper, fundIdentityMapper,
                        new TransactionTemplate(new DataSourceTransactionManager(target)),
                        Clock.systemUTC(), new ObjectMapper(), "test-token");

                SecurityMasterReview approved = service.review(4663, address(),
                        new SecurityMasterReviewService.ReviewRequest("APPROVED", "EQUITY", "0000320193",
                                "Apple Inc.", "Apple", "NASDAQ", "Technology", "Consumer electronics",
                                "https://www.apple.com", List.of("SEC", "IBKR"), "reviewer@test", "Matched by filing and exchange evidence.", "AAPL"));

                assertEquals(SecurityMasterReview.ReviewStatus.APPROVED, approved.reviewStatus());
                assertEquals(1, approved.events().size());
                assertEquals("PENDING", approved.events().getFirst().previousStatus());
                assertEquals("0000320193", securityMasterMapper.find(4663, address()).cik());
                CompanyProfileMapper.Row profile = companyProfileMapper.find(4663, address());
                assertNotNull(profile);
                assertEquals("Apple", profile.displayName());
                assertEquals(CompanyProfileObservation.QualityStatus.VERIFIED, profile.qualityStatus());
                assertEquals(List.of("SEC", "IBKR"), approved.sourceSet());
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    @Test
    void etfApprovalPublishesAndPromotesFundIdentityAtomically() throws Exception {
        MysqlDataSource server = database();
        String schema = "f167a2_etf_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                insertEtfCandidate(target);
                insertFundIdentity(target, "REVIEW_REQUIRED");
                SecurityMasterReviewService service = service(target);
                SecurityFundIdentityMapper fundMapper = mapper(target, SecurityFundIdentityMapper.class);

                SecurityMasterReview queued = service.find(4663, etfAddress());
                assertEquals(List.of("SEC_COMPANY_TICKERS", "SEC_COMPANY_TICKERS_MF"), queued.sourceSet());
                assertEquals("0001100663", queued.fundRegistrantCik());
                assertEquals("S000004354", queued.fundSeriesId());
                assertEquals("C000012084", queued.fundClassId());
                assertEquals("REVIEW_REQUIRED", queued.fundQualityStatus());

                SecurityMasterReview approved = service.review(4663, etfAddress(),
                        new SecurityMasterReviewService.ReviewRequest("APPROVED", "ETF", "0001100663",
                                "iShares Semiconductor ETF", "SOXX", null, null, null, null,
                                List.of("SEC_COMPANY_TICKERS_MF"), "reviewer@test",
                                "Matched SEC mutual fund registrant, series, and class evidence.", "SOXX"));

                assertEquals(SecurityMasterReview.ReviewStatus.APPROVED, approved.reviewStatus());
                assertEquals("ETF", approved.securityType());
                assertEquals("0001100663", securityMasterMapper(target).find(4663, etfAddress()).cik());
                assertEquals(SecurityFundIdentity.QualityStatus.VERIFIED, fundMapper.findIdentity(4663, etfAddress()).qualityStatus());

                SecurityMasterReview retired = service.review(4663, etfAddress(),
                        new SecurityMasterReviewService.ReviewRequest("RETIRED", "ETF", "0001100663",
                                "iShares Semiconductor ETF", "SOXX", null, null, null, null,
                                List.of("SEC_COMPANY_TICKERS_MF"), "reviewer@test", "Retired for re-review.", "SOXX"));

                assertEquals(SecurityMasterReview.ReviewStatus.RETIRED, retired.reviewStatus());
                assertEquals(List.of(retired), service.queue());
                assertEquals(SecurityMasterReview.ReviewStatus.RETIRED, retired.events().getFirst().nextStatus());
                assertEquals(SecurityMasterReview.ReviewStatus.APPROVED, retired.events().getLast().nextStatus());
                assertEquals(SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, fundMapper.findIdentity(4663, etfAddress()).qualityStatus());
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    @Test
    void etfApprovalRequiresMutualFundEvidence() throws Exception {
        MysqlDataSource server = database();
        String schema = "f167a2_etf_validation_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                insertEtfCandidate(target);
                insertFundIdentity(target, "REVIEW_REQUIRED");
                SecurityMasterReviewService service = service(target);

                assertThrows(org.springframework.web.server.ResponseStatusException.class,
                        () -> service.review(4663, etfAddress(),
                                new SecurityMasterReviewService.ReviewRequest("APPROVED", "ETF", "0001100663",
                                        "iShares Semiconductor ETF", "SOXX", null, null, null, null,
                                        List.of("SEC_COMPANY_TICKERS"), "reviewer@test",
                                        "Missing SEC mutual fund evidence.", "SOXX")));

                assertNull(securityMasterMapper(target).find(4663, etfAddress()));
                assertEquals(SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, mapper(target, SecurityFundIdentityMapper.class)
                        .findIdentity(4663, etfAddress()).qualityStatus());
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private static void insertCandidate(MysqlDataSource database) throws Exception {
        String sql = "INSERT INTO company_profile_candidate "
                + "(chain_id, contract_address, ticker, token_name, candidate_status, cik, legal_name, "
                + "source_name, source_url, observed_at, reason) VALUES (4663, ?, 'AAPL', 'Apple Token', "
                + "'VERIFIED', '0000320193', 'Apple Inc.', 'SEC_COMPANY_TICKERS', 'https://www.sec.gov/files/company_tickers.json', "
                + "CURRENT_TIMESTAMP(6), 'Exact ticker match')";
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, address());
            statement.executeUpdate();
        }
    }

    private static void insertEtfCandidate(MysqlDataSource database) throws Exception {
        String sql = "INSERT INTO company_profile_candidate "
                + "(chain_id, contract_address, ticker, token_name, candidate_status, cik, legal_name, "
                + "source_name, source_url, observed_at, reason) VALUES (4663, ?, 'SOXX', 'SOXX Token', "
                + "'REVIEW_REQUIRED', NULL, NULL, 'SEC_COMPANY_TICKERS', 'https://www.sec.gov/files/company_tickers.json', "
                + "CURRENT_TIMESTAMP(6), 'Ticker is absent from SEC company_tickers.json and requires manual mapping')";
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, etfAddress());
            statement.executeUpdate();
        }
    }

    private static void insertFundIdentity(MysqlDataSource database, String qualityStatus) throws Exception {
        String sql = "INSERT INTO security_fund_identity "
                + "(chain_id, contract_address, ticker, registrant_cik, series_id, class_id, source_name, "
                + "source_url, observed_at, quality_status, reason) VALUES (4663, ?, 'SOXX', '0001100663', "
                + "'S000004354', 'C000012084', 'SEC_COMPANY_TICKERS_MF', 'https://www.sec.gov/files/company_tickers_mf.json', "
                + "CURRENT_TIMESTAMP(6), ?, 'Exact mutual fund ticker match')";
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, etfAddress());
            statement.setString(2, qualityStatus);
            statement.executeUpdate();
        }
    }

    @Intercepts(@Signature(type = Executor.class, method = "query",
            args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}))
    private static final class QueryCounter implements Interceptor {
        private int count;

        @Override
        public Object intercept(Invocation invocation) throws Throwable {
            count++;
            return invocation.proceed();
        }
    }

    private static SecurityMasterReviewService service(MysqlDataSource database) {
        return service(database, MapperSessions.factory(database));
    }

    private static SecurityMasterReviewService service(MysqlDataSource database, SqlSessionFactory factory) {
        org.mybatis.spring.SqlSessionTemplate sessions = new org.mybatis.spring.SqlSessionTemplate(factory);
        return new SecurityMasterReviewService(sessions.getMapper(SecurityMasterReviewMapper.class),
                sessions.getMapper(SecurityMasterMapper.class), sessions.getMapper(CompanyProfileMapper.class),
                sessions.getMapper(SecurityFundIdentityMapper.class),
                new TransactionTemplate(new DataSourceTransactionManager(database)), Clock.systemUTC(),
                new ObjectMapper(), "test-token");
    }

    private static SecurityMasterMapper securityMasterMapper(MysqlDataSource database) {
        return mapper(database, SecurityMasterMapper.class);
    }

    private static <T> T mapper(MysqlDataSource database, Class<T> mapperType) {
        SqlSessionFactory factory = MapperSessions.factory(database);
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(mapperType);
    }

    private static String address() {
        return "0x1111111111111111111111111111111111111111";
    }

    private static String etfAddress() {
        return "0x2222222222222222222222222222222222222222";
    }

    private static MysqlDataSource database() {
        MysqlDataSource database = new MysqlDataSource();
        database.setURL(System.getenv().getOrDefault("CATALOG_TEST_SERVER_URL", "jdbc:mysql://127.0.0.1:3306/"));
        database.setUser(System.getenv().getOrDefault("CATALOG_TEST_USER", "root"));
        database.setPassword(System.getenv().getOrDefault("CATALOG_TEST_PASSWORD", ""));
        return database;
    }

    private static MysqlDataSource database(String schema) {
        MysqlDataSource database = database();
        database.setURL(database().getUrl() + schema);
        return database;
    }
}
