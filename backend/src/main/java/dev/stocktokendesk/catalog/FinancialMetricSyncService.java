package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class FinancialMetricSyncService {
    private final SecurityMasterService securityMasterService;
    private final SecCompanyFactsClient client;
    private final SecCompanyFactsNormalizer normalizer;
    private final FinancialMetricPersistenceService persistence;
    private final SecurityFundIdentityMapper fundIdentityMapper;
    private final Clock clock;

    FinancialMetricSyncService(SecurityMasterService securityMasterService, SecCompanyFactsClient client,
                               SecCompanyFactsNormalizer normalizer, FinancialMetricPersistenceService persistence,
                               SecurityFundIdentityMapper fundIdentityMapper) {
        this(securityMasterService, client, normalizer, persistence, fundIdentityMapper, Clock.systemUTC());
    }

    FinancialMetricSyncService(SecurityMasterService securityMasterService, SecCompanyFactsClient client,
                               SecCompanyFactsNormalizer normalizer, FinancialMetricPersistenceService persistence,
                               SecurityFundIdentityMapper fundIdentityMapper, Clock clock) {
        this.securityMasterService = securityMasterService;
        this.client = client;
        this.normalizer = normalizer;
        this.persistence = persistence;
        this.fundIdentityMapper = fundIdentityMapper;
        this.clock = clock;
    }

    FinancialMetricSyncReport sync() throws IOException {
        int eligibleAssets = 0;
        int synchronizedAssets = 0;
        int noObservationAssets = 0;
        int fundAssetsSkipped = 0;
        int observationsWritten = 0;
        List<String> failures = new ArrayList<>();

        for (SecurityMaster security : securityMasterService.findAll()) {
            if (security.qualityStatus() != SecurityMaster.QualityStatus.VERIFIED) {
                continue;
            }
            SecurityFundIdentityMapper.Row fundIdentity = fundIdentityMapper.findIdentity(
                    security.chainId(), security.contractAddress());
            if (fundIdentity != null
                    && fundIdentity.qualityStatus() == SecurityFundIdentity.QualityStatus.VERIFIED) {
                fundAssetsSkipped++;
                continue;
            }
            eligibleAssets++;
            try {
                JsonNode document = client.fetch(security.cik());
                List<FinancialMetricObservation> observations = normalizer.normalize(security, document, clock.instant());
                if (observations.isEmpty()) {
                    noObservationAssets++;
                    continue;
                }
                for (FinancialMetricObservation observation : observations) {
                    persistence.upsert(observation);
                    observationsWritten++;
                }
                synchronizedAssets++;
            } catch (IOException failure) {
                failures.add(security.cik() + ": " + failure.getMessage());
            }
        }

        FinancialMetricSyncReport report = new FinancialMetricSyncReport(eligibleAssets, synchronizedAssets,
                noObservationAssets, fundAssetsSkipped, observationsWritten, failures);
        if (report.failedAssets() > 0) {
            throw new IOException("SEC Company Facts sync failed for " + report.failedAssets()
                    + " assets after processing " + report.eligibleAssets() + " eligible assets: " + report.failures());
        }
        return report;
    }
}
