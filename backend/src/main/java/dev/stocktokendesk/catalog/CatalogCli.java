package dev.stocktokendesk.catalog;

import dev.stocktokendesk.cli.CliDiagnostics;
import dev.stocktokendesk.storage.MapperSessions;
import dev.stocktokendesk.storage.ProjectDatabase;

import java.nio.file.Path;
import java.util.List;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
import org.flywaydb.core.Flyway;

public final class CatalogCli {
    private static final String COMMAND_COMPANY_PROFILE_SEC_SYNC = "company-profile-sec-sync";
    private static final String COMMAND_SECURITY_FUND_IDENTITY_SYNC = "security-fund-identity-sync";
    private static final String COMMAND_SECURITY_MASTER_REVIEW_BATCH = "security-master-review-batch";
    private static final String COMMAND_SECURITY_FUND_REVIEW_BATCH = "security-fund-review-batch";
    private static final String COMMAND_COMPANY_PROFILE_BATCH_SYNC = "company-profile-batch-sync";
    private static final String COMMAND_FINANCIAL_COVERAGE = "financial-coverage";
    private static final String COMMAND_FINANCIAL_SYNC = "financial-sync";
    private static final String COMMAND_IMPORT = "import";
    private static final String COMMAND_LATEST = "latest";
    private static final String COMMAND_MIGRATE = "migrate";
    private static final String COMMAND_PRESENTATION_REVIEW = "presentation-review";
    private static final String USAGE = "Usage: CatalogCli " + COMMAND_MIGRATE + " | " + COMMAND_IMPORT
            + " <reconciliation.json> | " + COMMAND_LATEST + " | " + COMMAND_FINANCIAL_SYNC
            + " | " + COMMAND_COMPANY_PROFILE_SEC_SYNC + " | " + COMMAND_COMPANY_PROFILE_BATCH_SYNC
            + " | " + COMMAND_SECURITY_FUND_IDENTITY_SYNC + " | " + COMMAND_SECURITY_MASTER_REVIEW_BATCH
            + " | " + COMMAND_SECURITY_FUND_REVIEW_BATCH + " <evidence.json> | " + COMMAND_PRESENTATION_REVIEW
            + " <chainId> <address> <status> <reviewer> | " + COMMAND_FINANCIAL_COVERAGE;
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals(COMMAND_COMPANY_PROFILE_SEC_SYNC)) {
            CliDiagnostics.run("SEC company sync", () -> {
                SecCompanyMapper mapper = new org.mybatis.spring.SqlSessionTemplate(
                        MapperSessions.factory(ProjectDatabase.fromEnvironment())).getMapper(SecCompanyMapper.class);
                String agent = System.getenv().getOrDefault(CatalogPropertyKeys.SEC_USER_AGENT, SecHttpDefaults.USER_AGENT);
                SecCompanySync.sync(mapper, new SecSubmissionClient(agent), Clock.systemUTC());
            });
        } else if (args.length == 1 && args[0].equals(COMMAND_SECURITY_FUND_IDENTITY_SYNC)) {
            CliDiagnostics.run("security fund identity sync", () -> {
                SecurityFundIdentitySyncReport report = securityFundIdentitySyncService().sync();
                System.out.printf("SEC fund identities synchronized: total=%d, matched=%d, ambiguous=%d, skipped=%d%n",
                        report.totalAssets(), report.matched(), report.ambiguous(), report.skipped());
            });
        } else if (args.length == 1 && args[0].equals(COMMAND_SECURITY_MASTER_REVIEW_BATCH)) {
            CliDiagnostics.run("security master review batch", () -> {
                SecurityMasterReviewBatchReport report = securityMasterReviewService().approveSecExactMatches();
                System.out.printf("Security master reviews applied: eligible=%d, approved=%d, skipped=%d%n",
                        report.eligible(), report.approved(), report.skipped());
            });
        } else if (args.length == 2 && args[0].equals(COMMAND_SECURITY_FUND_REVIEW_BATCH)) {
            CliDiagnostics.run("security fund review batch", () -> {
                com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
                List<SecurityFundReviewEvidence> evidence = objectMapper.readValue(
                        Path.of(args[1]).toFile(),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, SecurityFundReviewEvidence.class));
                SecurityMasterReviewBatchReport report = securityMasterReviewService()
                        .approveEtfFundIdentities(evidence);
                System.out.printf("ETF fund reviews applied: eligible=%d, approved=%d, skipped=%d%n",
                        report.eligible(), report.approved(), report.skipped());
            });
        } else if (args.length == 1 && args[0].equals(COMMAND_COMPANY_PROFILE_BATCH_SYNC)) {
            CliDiagnostics.run("company profile batch sync", () -> {
                CompanyProfileCandidateSyncReport report = companyProfileCandidateSyncService().sync();
                System.out.printf("Company profile candidates synchronized: total=%d, VERIFIED=%d, REVIEW_REQUIRED=%d, UNAVAILABLE=%d%n",
                        report.total(), report.verified(), report.reviewRequired(), report.unavailable());
            });
        } else if (args.length == 1 && args[0].equals(COMMAND_FINANCIAL_COVERAGE)) {
            CliDiagnostics.run("financial coverage", () -> {
                FinancialCoverageReport report = financialCoverageService().latest();
                System.out.printf("Financial coverage: total=%d, ready=%d, fund-profile=%d, no-observation=%d, security-review=%d, fund-review=%d%n",
                        report.totalAssets(), report.readyAssets(), report.fundProfileAssets(),
                        report.noObservationAssets(), report.securityReviewRequiredAssets(), report.fundReviewRequiredAssets());
                report.assets().forEach(asset -> System.out.printf("%s | %s | metrics=%d | period=%s%n",
                        asset.ticker(), asset.status(), asset.verifiedMetricCount(), asset.latestPeriodEnd()));
            });
        } else if (args.length == 1 && args[0].equals(COMMAND_FINANCIAL_SYNC)) {
            CliDiagnostics.run("financial sync", () -> {
                FinancialMetricSyncReport report = financialSyncService().sync();
                System.out.printf("Financial metrics synchronized: eligible=%d, assets=%d, no-observation=%d, fund-skipped=%d, observations=%d%n",
                        report.eligibleAssets(), report.synchronizedAssets(), report.noObservationAssets(),
                        report.fundAssetsSkipped(), report.observationsWritten());
            });
        } else if (args.length == 2 && args[0].equals(COMMAND_IMPORT)) {
            CliDiagnostics.run("catalog import", () -> {
                RhjSnapshot snapshot = RhjSnapshot.read(Path.of(args[1]));
                long version = service().publish(snapshot);
                System.out.printf("Snapshot %d: %s, %d tokens%n", version, snapshot.observedDate(), snapshot.tokens().size());
            });
        } else if (args.length == 1 && args[0].equals(COMMAND_LATEST)) {
            CliDiagnostics.run("catalog latest", () -> {
                Optional<RhjSnapshot> latest = service().latest();
                System.out.println(latest.map(s -> "Latest snapshot: " + s.observedDate() + ", " + s.tokens().size() + " tokens")
                        .orElse("No published snapshot"));
            });
        } else if (args.length == 1 && args[0].equals(COMMAND_MIGRATE)) {
            CliDiagnostics.run("catalog migrate", () -> Flyway.configure().dataSource(ProjectDatabase.fromEnvironment()).load().migrate());
        } else if (args.length == 5 && args[0].equals(COMMAND_PRESENTATION_REVIEW)) {
            CliDiagnostics.run("asset presentation review", () -> {
                int chainId = Integer.parseInt(args[1]);
                AssetPresentation.ReviewStatus status = AssetPresentation.ReviewStatus.valueOf(args[3].toUpperCase(Locale.ROOT));
                AssetPresentationReviewService reviewService = presentationReviewService();
                reviewService.review(chainId, args[2], status, args[4], "CLI review command");
                System.out.printf("Asset presentation %s: %d/%s%n", status, chainId, args[2]);
            });
        } else {
            throw new IllegalArgumentException(USAGE);
        }
    }

    private static AssetPresentationReviewService presentationReviewService() {
        javax.sql.DataSource database = ProjectDatabase.fromEnvironment();
        org.apache.ibatis.session.SqlSessionFactory factory = MapperSessions.factory(database);
        org.mybatis.spring.SqlSessionTemplate sessions = new org.mybatis.spring.SqlSessionTemplate(factory);
        AssetPresentationReviewMapper mapper = sessions.getMapper(AssetPresentationReviewMapper.class);
        org.springframework.transaction.support.TransactionTemplate transactions =
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource.DataSourceTransactionManager(database));
        return new AssetPresentationReviewService(mapper, transactions, Clock.systemUTC(), "CLI");
    }

    private static SecurityFundIdentitySyncService securityFundIdentitySyncService() {
        javax.sql.DataSource database = ProjectDatabase.fromEnvironment();
        org.apache.ibatis.session.SqlSessionFactory factory = MapperSessions.factory(database);
        org.mybatis.spring.SqlSessionTemplate sessions = new org.mybatis.spring.SqlSessionTemplate(factory);
        org.springframework.core.env.StandardEnvironment environment = new org.springframework.core.env.StandardEnvironment();
        com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
        org.springframework.web.reactive.function.client.WebClient.Builder builder =
                org.springframework.web.reactive.function.client.WebClient.builder();
        java.net.URI endpoint = java.net.URI.create(environment.getProperty(CatalogPropertyKeys.SEC_MUTUAL_FUNDS_URL,
                SecHttpDefaults.MUTUAL_FUNDS_URL));
        SecMutualFundReferenceClient referenceClient = SecMutualFundReferenceApiClient.create(
                builder.defaultHeader("User-Agent", environment.getProperty(CatalogPropertyKeys.SEC_USER_AGENT,
                        SecHttpDefaults.USER_AGENT)), objectMapper, endpoint);
        return new SecurityFundIdentitySyncService(new CatalogService(new CatalogDao(factory)),
                sessions.getMapper(CompanyProfileCandidateMapper.class),
                sessions.getMapper(SecurityFundIdentityMapper.class), referenceClient,
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource.DataSourceTransactionManager(database)),
                Clock.systemUTC());
    }

    private static SecurityMasterReviewService securityMasterReviewService() {
        javax.sql.DataSource database = ProjectDatabase.fromEnvironment();
        org.apache.ibatis.session.SqlSessionFactory factory = MapperSessions.factory(database);
        org.mybatis.spring.SqlSessionTemplate sessions = new org.mybatis.spring.SqlSessionTemplate(factory);
        com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
        return new SecurityMasterReviewService(
                sessions.getMapper(SecurityMasterReviewMapper.class),
                sessions.getMapper(SecurityMasterMapper.class),
                sessions.getMapper(CompanyProfileMapper.class),
                sessions.getMapper(SecurityFundIdentityMapper.class),
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource.DataSourceTransactionManager(database)),
                Clock.systemUTC(), objectMapper, "CLI");
    }

    private static CompanyProfileCandidateSyncService companyProfileCandidateSyncService() {
        javax.sql.DataSource database = ProjectDatabase.fromEnvironment();
        org.apache.ibatis.session.SqlSessionFactory factory = MapperSessions.factory(database);
        org.mybatis.spring.SqlSessionTemplate sessions = new org.mybatis.spring.SqlSessionTemplate(factory);
        org.springframework.core.env.StandardEnvironment environment = new org.springframework.core.env.StandardEnvironment();
        com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
        org.springframework.web.reactive.function.client.WebClient.Builder builder =
                org.springframework.web.reactive.function.client.WebClient.builder();
        java.net.URI endpoint = java.net.URI.create(environment.getProperty(CatalogPropertyKeys.SEC_COMPANY_TICKERS_URL,
                SecHttpDefaults.COMPANY_TICKERS_URL));
        SecCompanyTickerReferenceClient referenceClient = SecCompanyTickerReferenceApiClient.create(
                builder.defaultHeader("User-Agent",
                        environment.getProperty(CatalogPropertyKeys.SEC_USER_AGENT, SecHttpDefaults.USER_AGENT)),
                objectMapper, endpoint);
        return new CompanyProfileCandidateSyncService(new CatalogService(new CatalogDao(factory)),
                sessions.getMapper(CompanyProfileCandidateMapper.class), referenceClient, Clock.systemUTC());
    }

    private static FinancialCoverageService financialCoverageService() {
        org.mybatis.spring.SqlSessionTemplate sessions = new org.mybatis.spring.SqlSessionTemplate(
                MapperSessions.factory(ProjectDatabase.fromEnvironment()));
        return new FinancialCoverageService(sessions.getMapper(FinancialCoverageMapper.class), "CLI");
    }

    private static FinancialMetricSyncService financialSyncService() {
        org.mybatis.spring.SqlSessionTemplate sessions = new org.mybatis.spring.SqlSessionTemplate(MapperSessions.factory(ProjectDatabase.fromEnvironment()));
        SecurityMasterMapper securityMapper = sessions.getMapper(SecurityMasterMapper.class);
        FinancialMetricMapper metricMapper = sessions.getMapper(FinancialMetricMapper.class);
        org.springframework.web.reactive.function.client.WebClient.Builder builder = org.springframework.web.reactive.function.client.WebClient.builder();
        org.springframework.core.env.StandardEnvironment environment = new org.springframework.core.env.StandardEnvironment();
        com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
        java.net.URI baseUrl = java.net.URI.create(environment.getProperty(CatalogPropertyKeys.SEC_COMPANY_FACTS_BASE_URL, SecHttpDefaults.COMPANY_FACTS_BASE_URL));
        SecCompanyFactsClient client = SecCompanyFactsClient.create(builder.defaultHeader("User-Agent", environment.getProperty(CatalogPropertyKeys.SEC_USER_AGENT, SecHttpDefaults.USER_AGENT)), objectMapper, baseUrl);
        return new FinancialMetricSyncService(new SecurityMasterService(securityMapper), client,
                new SecCompanyFactsNormalizer(), new FinancialMetricPersistenceService(metricMapper),
                sessions.getMapper(SecurityFundIdentityMapper.class));
    }

    private static CatalogService service() {
        return new CatalogService(new CatalogDao(MapperSessions.factory(ProjectDatabase.fromEnvironment())));
    }
}
