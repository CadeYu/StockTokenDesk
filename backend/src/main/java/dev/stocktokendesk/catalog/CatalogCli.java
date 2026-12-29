package dev.stocktokendesk.catalog;

import dev.stocktokendesk.cli.CliDiagnostics;
import dev.stocktokendesk.storage.MapperSessions;
import dev.stocktokendesk.storage.ProjectDatabase;
import javax.sql.DataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.web.reactive.function.client.WebClient;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.time.Clock;
import java.util.Optional;
import org.flywaydb.core.Flyway;

public final class CatalogCli {
    private static final String CLI_ACTOR = "CLI";
    private static final String CLI_REVIEW_REASON = "CLI review command";
    private static final int COMMAND_ONLY_ARGUMENT_COUNT = 1;
    private static final int SINGLE_PARAMETER_ARGUMENT_COUNT = 2;
    private static final int PRESENTATION_REVIEW_ARGUMENT_COUNT = 5;

    private enum Command {
        COMPANY_PROFILE_SEC_SYNC("company-profile-sec-sync", COMMAND_ONLY_ARGUMENT_COUNT, "company-profile-sec-sync"),
        SECURITY_FUND_IDENTITY_SYNC("security-fund-identity-sync", COMMAND_ONLY_ARGUMENT_COUNT, "security-fund-identity-sync"),
        SECURITY_MASTER_REVIEW_BATCH("security-master-review-batch", COMMAND_ONLY_ARGUMENT_COUNT, "security-master-review-batch"),
        SECURITY_FUND_REVIEW_BATCH("security-fund-review-batch", SINGLE_PARAMETER_ARGUMENT_COUNT, "security-fund-review-batch <evidence.json>"),
        COMPANY_PROFILE_BATCH_SYNC("company-profile-batch-sync", COMMAND_ONLY_ARGUMENT_COUNT, "company-profile-batch-sync"),
        FINANCIAL_COVERAGE("financial-coverage", COMMAND_ONLY_ARGUMENT_COUNT, "financial-coverage"),
        FINANCIAL_SYNC("financial-sync", COMMAND_ONLY_ARGUMENT_COUNT, "financial-sync"),
        IMPORT("import", SINGLE_PARAMETER_ARGUMENT_COUNT, "import <reconciliation.json>"),
        LATEST("latest", COMMAND_ONLY_ARGUMENT_COUNT, "latest"),
        MIGRATE("migrate", COMMAND_ONLY_ARGUMENT_COUNT, "migrate"),
        PRESENTATION_REVIEW("presentation-review", PRESENTATION_REVIEW_ARGUMENT_COUNT, "presentation-review <chainId> <address> <status> <reviewer>");

        private final String name;
        private final int argumentCount;
        private final String syntax;

        Command(String name, int argumentCount, String syntax) {
            this.name = name;
            this.argumentCount = argumentCount;
            this.syntax = syntax;
        }

        private boolean matches(String[] args) {
            return args.length == argumentCount && name.equals(args[0]);
        }

        private static Command from(String[] args) {
            return Arrays.stream(values())
                    .filter(command -> command.matches(args))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(usage()));
        }

        private static String usage() {
            return "Usage: CatalogCli " + Arrays.stream(values())
                    .map(command -> command.syntax)
                    .reduce((left, right) -> left + " | " + right)
                    .orElseThrow();
        }
    }
    public static void main(String[] args) throws Exception {
        Command command = Command.from(args);
        switch (command) {
            case COMPANY_PROFILE_SEC_SYNC -> runCompanyProfileSecSync();
            case SECURITY_FUND_IDENTITY_SYNC -> runSecurityFundIdentitySync();
            case SECURITY_MASTER_REVIEW_BATCH -> runSecurityMasterReviewBatch();
            case SECURITY_FUND_REVIEW_BATCH -> runSecurityFundReviewBatch(Path.of(args[1]));
            case COMPANY_PROFILE_BATCH_SYNC -> runCompanyProfileBatchSync();
            case FINANCIAL_COVERAGE -> runFinancialCoverage();
            case FINANCIAL_SYNC -> runFinancialSync();
            case IMPORT -> runImport(Path.of(args[1]));
            case LATEST -> runLatest();
            case MIGRATE -> runMigrate();
            case PRESENTATION_REVIEW -> runPresentationReview(args);
        }
    }

    private static void runCompanyProfileSecSync() {
        CliDiagnostics.run("SEC company sync", () -> {
            SecCompanyMapper mapper = CliPersistence.open().sessions().getMapper(SecCompanyMapper.class);
            String agent = System.getenv().getOrDefault(CatalogPropertyKeys.SEC_USER_AGENT, SecHttpDefaults.USER_AGENT);
            SecCompanySync.sync(mapper, new SecSubmissionClient(agent), Clock.systemUTC());
        });
    }

    private static void runSecurityFundIdentitySync() {
        CliDiagnostics.run("security fund identity sync", () -> {
            SecurityFundIdentitySyncReport report = securityFundIdentitySyncService().sync();
            System.out.printf("SEC fund identities synchronized: total=%d, matched=%d, ambiguous=%d, skipped=%d%n",
                    report.totalAssets(), report.matched(), report.ambiguous(), report.skipped());
        });
    }

    private static void runSecurityMasterReviewBatch() {
        CliDiagnostics.run("security master review batch", () -> {
            SecurityMasterReviewBatchReport report = securityMasterReviewService().approveSecExactMatches();
            System.out.printf("Security master reviews applied: eligible=%d, approved=%d, skipped=%d%n",
                    report.eligible(), report.approved(), report.skipped());
        });
    }

    private static void runSecurityFundReviewBatch(Path evidencePath) {
        CliDiagnostics.run("security fund review batch", () -> {
            ObjectMapper objectMapper = new ObjectMapper();
            List<SecurityFundReviewEvidence> evidence = objectMapper.readValue(
                    evidencePath.toFile(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, SecurityFundReviewEvidence.class));
            SecurityMasterReviewBatchReport report = securityMasterReviewService()
                    .approveEtfFundIdentities(evidence);
            System.out.printf("ETF fund reviews applied: eligible=%d, approved=%d, skipped=%d%n",
                    report.eligible(), report.approved(), report.skipped());
        });
    }

    private static void runCompanyProfileBatchSync() {
        CliDiagnostics.run("company profile batch sync", () -> {
            CompanyProfileCandidateSyncReport report = companyProfileCandidateSyncService().sync();
            System.out.printf("Company profile candidates synchronized: total=%d, VERIFIED=%d, REVIEW_REQUIRED=%d, UNAVAILABLE=%d%n",
                    report.total(), report.verified(), report.reviewRequired(), report.unavailable());
        });
    }

    private static void runFinancialCoverage() {
        CliDiagnostics.run("financial coverage", () -> {
            FinancialCoverageReport report = financialCoverageService().latest();
            System.out.printf("Financial coverage: total=%d, ready=%d, fund-profile=%d, no-observation=%d, security-review=%d, fund-review=%d%n",
                    report.totalAssets(), report.readyAssets(), report.fundProfileAssets(),
                    report.noObservationAssets(), report.securityReviewRequiredAssets(), report.fundReviewRequiredAssets());
            report.assets().forEach(asset -> System.out.printf("%s | %s | metrics=%d | period=%s%n",
                    asset.ticker(), asset.status(), asset.verifiedMetricCount(), asset.latestPeriodEnd()));
        });
    }

    private static void runFinancialSync() {
        CliDiagnostics.run("financial sync", () -> {
            FinancialMetricSyncReport report = financialSyncService().sync();
            System.out.printf("Financial metrics synchronized: eligible=%d, assets=%d, no-observation=%d, fund-skipped=%d, observations=%d%n",
                    report.eligibleAssets(), report.synchronizedAssets(), report.noObservationAssets(),
                    report.fundAssetsSkipped(), report.observationsWritten());
        });
    }

    private static void runImport(Path snapshotPath) {
        CliDiagnostics.run("catalog import", () -> {
            RhjSnapshot snapshot = RhjSnapshot.read(snapshotPath);
            long version = service().publish(snapshot);
            System.out.printf("Snapshot %d: %s, %d tokens%n", version, snapshot.observedDate(), snapshot.tokens().size());
        });
    }

    private static void runLatest() {
        CliDiagnostics.run("catalog latest", () -> {
            Optional<RhjSnapshot> latest = service().latest();
            System.out.println(latest.map(snapshot -> "Latest snapshot: " + snapshot.observedDate() + ", "
                            + snapshot.tokens().size() + " tokens")
                    .orElse("No published snapshot"));
        });
    }

    private static void runMigrate() {
        CliDiagnostics.run("catalog migrate", () -> Flyway.configure()
                .dataSource(ProjectDatabase.fromEnvironment()).load().migrate());
    }

    private static void runPresentationReview(String[] args) {
        CliDiagnostics.run("asset presentation review", () -> {
            int chainId = Integer.parseInt(args[1]);
            AssetPresentation.ReviewStatus status = AssetPresentation.ReviewStatus.fromInput(args[3]);
            AssetPresentationReviewService reviewService = presentationReviewService();
            reviewService.review(chainId, args[2], status, args[4], CLI_REVIEW_REASON);
            System.out.printf("Asset presentation %s: %d/%s%n", status, chainId, args[2]);
        });
    }

    private static AssetPresentationReviewService presentationReviewService() {
        CliPersistence persistence = CliPersistence.open();
        AssetPresentationReviewMapper mapper = persistence.sessions().getMapper(AssetPresentationReviewMapper.class);
        return new AssetPresentationReviewService(mapper, persistence.transactions(), Clock.systemUTC(), CLI_ACTOR);
    }

    private static SecurityFundIdentitySyncService securityFundIdentitySyncService() {
        CliPersistence persistence = CliPersistence.open();
        SqlSessionTemplate sessions = persistence.sessions();
        CliHttp http = CliHttp.open();
        URI endpoint = URI.create(http.property(CatalogPropertyKeys.SEC_MUTUAL_FUNDS_URL,
                SecHttpDefaults.MUTUAL_FUNDS_URL));
        SecMutualFundReferenceClient referenceClient = SecMutualFundReferenceApiClient.create(
                http.builder(), http.objectMapper(), endpoint);
        return new SecurityFundIdentitySyncService(new CatalogService(new CatalogDao(persistence.factory())),
                sessions.getMapper(CompanyProfileCandidateMapper.class),
                sessions.getMapper(SecurityFundIdentityMapper.class), referenceClient,
                persistence.transactions(),
                Clock.systemUTC());
    }

    private static SecurityMasterReviewService securityMasterReviewService() {
        CliPersistence persistence = CliPersistence.open();
        SqlSessionTemplate sessions = persistence.sessions();
        ObjectMapper objectMapper = new ObjectMapper();
        return new SecurityMasterReviewService(
                sessions.getMapper(SecurityMasterReviewMapper.class),
                sessions.getMapper(SecurityMasterMapper.class),
                sessions.getMapper(CompanyProfileMapper.class),
                sessions.getMapper(SecurityFundIdentityMapper.class),
                persistence.transactions(),
                Clock.systemUTC(), objectMapper, CLI_ACTOR);
    }

    private static CompanyProfileCandidateSyncService companyProfileCandidateSyncService() {
        CliPersistence persistence = CliPersistence.open();
        SqlSessionTemplate sessions = persistence.sessions();
        CliHttp http = CliHttp.open();
        URI endpoint = URI.create(http.property(CatalogPropertyKeys.SEC_COMPANY_TICKERS_URL,
                SecHttpDefaults.COMPANY_TICKERS_URL));
        SecCompanyTickerReferenceClient referenceClient = SecCompanyTickerReferenceApiClient.create(
                http.builder(), http.objectMapper(), endpoint);
        return new CompanyProfileCandidateSyncService(new CatalogService(new CatalogDao(persistence.factory())),
                sessions.getMapper(CompanyProfileCandidateMapper.class), referenceClient, Clock.systemUTC());
    }

    private static FinancialCoverageService financialCoverageService() {
        SqlSessionTemplate sessions = CliPersistence.open().sessions();
        return new FinancialCoverageService(sessions.getMapper(FinancialCoverageMapper.class), CLI_ACTOR);
    }

    private static FinancialMetricSyncService financialSyncService() {
        SqlSessionTemplate sessions = CliPersistence.open().sessions();
        SecurityMasterMapper securityMapper = sessions.getMapper(SecurityMasterMapper.class);
        FinancialMetricMapper metricMapper = sessions.getMapper(FinancialMetricMapper.class);
        CliHttp http = CliHttp.open();
        URI baseUrl = URI.create(http.property(CatalogPropertyKeys.SEC_COMPANY_FACTS_BASE_URL,
                SecHttpDefaults.COMPANY_FACTS_BASE_URL));
        SecCompanyFactsClient client = SecCompanyFactsClient.create(http.builder(), http.objectMapper(), baseUrl);
        return new FinancialMetricSyncService(new SecurityMasterService(securityMapper), client,
                new SecCompanyFactsNormalizer(), new FinancialMetricPersistenceService(metricMapper),
                sessions.getMapper(SecurityFundIdentityMapper.class));
    }

    private static CatalogService service() {
        return new CatalogService(new CatalogDao(CliPersistence.open().factory()));
    }

    private record CliHttp(StandardEnvironment environment, ObjectMapper objectMapper) {
        private static CliHttp open() {
            return new CliHttp(new StandardEnvironment(), new ObjectMapper());
        }

        private String property(String key, String fallback) {
            return environment.getProperty(key, fallback);
        }

        private WebClient.Builder builder() {
            return WebClient.builder().defaultHeader(HttpHeaders.USER_AGENT,
                    property(CatalogPropertyKeys.SEC_USER_AGENT, SecHttpDefaults.USER_AGENT));
        }
    }

    private record CliPersistence(DataSource database, SqlSessionFactory factory, SqlSessionTemplate sessions) {
        private static CliPersistence open() {
            DataSource database = ProjectDatabase.fromEnvironment();
            SqlSessionFactory factory = MapperSessions.factory(database);
            return new CliPersistence(database, factory, new SqlSessionTemplate(factory));
        }

        private TransactionTemplate transactions() {
            return new TransactionTemplate(new DataSourceTransactionManager(database));
        }
    }
}
