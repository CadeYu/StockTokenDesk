package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.cli.CliDiagnostics;
import dev.stocktokendesk.storage.MapperSessions;
import dev.stocktokendesk.storage.ProjectDatabase;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.sql.DataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flywaydb.core.Flyway;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.reactive.function.client.WebClient;

public final class CatalogCli {
    private static final String CLI_ACTOR = "CLI";
    private static final String CLI_REVIEW_REASON = "CLI review command";

    private enum Command {
        COMPANY_PROFILE_SEC_SYNC("company-profile-sec-sync", CatalogCli::runCompanyProfileSecSync),
        SECURITY_FUND_IDENTITY_SYNC("security-fund-identity-sync", CatalogCli::runSecurityFundIdentitySync),
        SECURITY_MASTER_REVIEW_BATCH("security-master-review-batch", CatalogCli::runSecurityMasterReviewBatch),
        SECURITY_FUND_REVIEW_BATCH("security-fund-review-batch",
                args -> runSecurityFundReviewBatch(Path.of(args.removeFirst())), "<evidence.json>"),
        COMPANY_PROFILE_BATCH_SYNC("company-profile-batch-sync", CatalogCli::runCompanyProfileBatchSync),
        FINANCIAL_COVERAGE("financial-coverage", CatalogCli::runFinancialCoverage),
        FINANCIAL_SYNC("financial-sync", CatalogCli::runFinancialSync),
        IMPORT("import", args -> runImport(Path.of(args.removeFirst())), "<reconciliation.json>"),
        LATEST("latest", CatalogCli::runLatest),
        MIGRATE("migrate", CatalogCli::runMigrate),
        PRESENTATION_REVIEW("presentation-review", CatalogCli::runPresentationReview,
                "<chainId>", "<address>", "<status>", "<reviewer>");

        private final String name;
        private final List<String> parameters;
        private final Consumer<Deque<String>> handler;

        Command(String name, Runnable handler) {
            this(name, ignored -> handler.run());
        }

        Command(String name, Consumer<Deque<String>> handler, String... parameters) {
            this.name = name;
            this.parameters = List.of(parameters);
            this.handler = handler;
        }

        private String syntax() {
            return parameters.isEmpty() ? name : name + " " + String.join(" ", parameters);
        }

        private static String commandUsage() {
            StringBuilder usage = new StringBuilder("Usage: CatalogCli ");
            for (Command command : values()) {
                if (usage.length() > "Usage: CatalogCli ".length()) usage.append(" | ");
                usage.append(command.syntax());
            }
            return usage.toString();
        }

        private static void dispatch(String[] args) {
            Deque<String> arguments = new ArrayDeque<>(Arrays.asList(args));
            String name = arguments.pollFirst();
            for (Command command : values()) {
                if (command.name.equals(name) && command.parameters.size() == arguments.size()) {
                    command.handler.accept(arguments);
                    return;
                }
            }
            throw new IllegalArgumentException(commandUsage());
        }
    }

    public static void main(String[] args) throws Exception {
        Command.dispatch(args);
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

    private static void runPresentationReview(Deque<String> args) {
        CliDiagnostics.run("asset presentation review", () -> {
            int chainId = Integer.parseInt(args.removeFirst());
            String address = args.removeFirst();
            AssetPresentation.ReviewStatus status = AssetPresentation.ReviewStatus.fromInput(args.removeFirst());
            String reviewer = args.removeFirst();
            presentationReviewService().review(chainId, address, status, reviewer, CLI_REVIEW_REASON);
            System.out.printf("Asset presentation %s: %d/%s%n", status, chainId, address);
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
