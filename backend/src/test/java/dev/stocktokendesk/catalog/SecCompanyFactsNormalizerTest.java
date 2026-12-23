package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class SecCompanyFactsNormalizerTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void normalizesReportedFactsAndDerivedOperatingMargin() throws Exception {
        String payload = """
                {
                  "facts": {
                    "us-gaap": {
                      "RevenueFromContractWithCustomerExcludingAssessedTax": {"units": {"USD": [
                        {"start":"2026-07-01","end":"2026-09-30","val":1572000000,"accn":"0001628280-26-068253","form":"10-Q","filed":"2026-10-29","fp":"Q3"}
                      ]}},
                      "NetIncomeLoss": {"units": {"USD": [
                        {"start":"2026-07-01","end":"2026-09-30","val":-227000000,"accn":"0001628280-26-068253","form":"10-Q","filed":"2026-10-29","fp":"Q3"}
                      ]}},
                      "EarningsPerShareDiluted": {"units": {"USD/shares": [
                        {"start":"2026-07-01","end":"2026-09-30","val":-0.32,"accn":"0001628280-26-068253","form":"10-Q","filed":"2026-10-29","fp":"Q3"}
                      ]}},
                      "OperatingIncomeLoss": {"units": {"USD": [
                        {"start":"2026-07-01","end":"2026-09-30","val":-283000000,"accn":"0001628280-26-068253","form":"10-Q","filed":"2026-10-29","fp":"Q3"}
                      ]}}
                    }
                  }
                }
                """;
        JsonNode document = JSON.readTree(payload);
        SecurityMaster security = new SecurityMaster(4663,
                "0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8", "0001315098", "Roblox Corporation",
                "SEC_COMPANY_FACTS_MAPPING", "https://data.sec.gov/api/xbrl/companyfacts/CIK0001315098.json",
                Instant.parse("2026-12-21T00:00:00Z"), SecurityMaster.QualityStatus.VERIFIED);

        List<FinancialMetricObservation> observations = new SecCompanyFactsNormalizer()
                .normalize(security, document, Instant.parse("2026-12-21T01:00:00Z"));

        assertEquals(4, observations.size());
        FinancialMetricObservation margin = observations.stream()
                .filter(observation -> observation.metric() == FinancialMetricObservation.Metric.OPERATING_MARGIN)
                .findFirst().orElseThrow();
        assertEquals("-18.002545", margin.value());
        assertEquals("%", margin.unit());
        assertEquals(FinancialMetricObservation.SourceType.DERIVED, margin.sourceType());
        assertTrue(observations.stream().filter(observation -> observation.metric() != FinancialMetricObservation.Metric.OPERATING_MARGIN)
                .allMatch(observation -> observation.sourceType() == FinancialMetricObservation.SourceType.REPORTED));
    }
    @Test
    void acceptsForeignIssuerAnnualFactsFromTwentyFiling() throws Exception {
        String payload = """
                {
                  "facts": {
                    "us-gaap": {
                      "Revenues": {"units": {"USD": [
                        {"start":"2025-01-01","end":"2025-12-31","val":1000,"accn":"0000000000-26-000001","form":"20-F","filed":"2026-03-01","fp":"FY"}
                      ]}},
                      "NetIncomeLoss": {"units": {"USD": [
                        {"start":"2025-01-01","end":"2025-12-31","val":100,"accn":"0000000000-26-000001","form":"20-F/A","filed":"2026-03-02","fp":"FY"}
                      ]}}
                    }
                  }
                }
                """;
        SecurityMaster security = new SecurityMaster(4663,
                "0x2222222222222222222222222222222222222222", "0000937966", "ASML HOLDING NV",
                "SEC_COMPANY_FACTS_MAPPING", "https://data.sec.gov/api/xbrl/companyfacts/CIK0000937966.json",
                Instant.parse("2026-12-21T00:00:00Z"), SecurityMaster.QualityStatus.VERIFIED);

        List<FinancialMetricObservation> observations = new SecCompanyFactsNormalizer()
                .normalize(security, JSON.readTree(payload), Instant.parse("2026-12-21T01:00:00Z"));

        assertTrue(observations.stream().anyMatch(item -> item.metric() == FinancialMetricObservation.Metric.REVENUE));
        assertTrue(observations.stream().anyMatch(item -> item.metric() == FinancialMetricObservation.Metric.NET_INCOME));
    }

    @Test
    void normalizesForeignIssuerIfrsFactsFromTwentyFiling() throws Exception {
        String payload = """
                {
                  "facts": {
                    "ifrs-full": {
                      "Revenue": {"units": {"USD": [
                        {"start":"2025-01-01","end":"2025-12-31","val":2000,"accn":"0000000000-26-000002","form":"20-F","filed":"2026-03-01","fp":"FY"}
                      ]}},
                      "ProfitLoss": {"units": {"USD": [
                        {"start":"2025-01-01","end":"2025-12-31","val":300,"accn":"0000000000-26-000002","form":"20-F","filed":"2026-03-01","fp":"FY"}
                      ]}},
                      "DilutedEarningsLossPerShare": {"units": {"USD/shares": [
                        {"end":"2025-12-31","val":1.25,"accn":"0000000000-26-000002","form":"20-F","filed":"2026-03-01","fp":"FY"}
                      ]}},
                      "ProfitLossFromOperatingActivities": {"units": {"USD": [
                        {"start":"2025-01-01","end":"2025-12-31","val":400,"accn":"0000000000-26-000002","form":"20-F","filed":"2026-03-01","fp":"FY"}
                      ]}}
                    }
                  }
                }
                """;
        SecurityMaster security = new SecurityMaster(4663,
                "0x3333333333333333333333333333333333333333", "0001046179", "Taiwan Semiconductor Manufacturing Company Limited",
                "SEC_COMPANY_FACTS_MAPPING", "https://data.sec.gov/api/xbrl/companyfacts/CIK0001046179.json",
                Instant.parse("2026-12-22T00:00:00Z"), SecurityMaster.QualityStatus.VERIFIED);

        List<FinancialMetricObservation> observations = new SecCompanyFactsNormalizer()
                .normalize(security, JSON.readTree(payload), Instant.parse("2026-12-22T01:00:00Z"));

        assertEquals(4, observations.size());
        assertEquals("20", observations.stream()
                .filter(item -> item.metric() == FinancialMetricObservation.Metric.OPERATING_MARGIN)
                .findFirst().orElseThrow().value());
    }

    @Test
    void doesNotCombineMetricsFromDifferentReportingPeriods() throws Exception {
        String payload = """
                {
                  "facts": {
                    "us-gaap": {
                      "RevenueFromContractWithCustomerExcludingAssessedTax": {"units": {"USD": [
                        {"start":"2014-01-01","end":"2014-12-31","val":1140,"accn":"0000000000-15-000001","form":"10-K","filed":"2015-02-01","fp":"FY"}
                      ]}},
                      "NetIncomeLoss": {"units": {"USD": [
                        {"start":"2026-01-01","end":"2026-09-30","val":142,"accn":"0000000000-26-000010","form":"10-Q","filed":"2026-11-07","fp":"Q3"}
                      ]}},
                      "EarningsPerShareDiluted": {"units": {"USD/shares": [
                        {"end":"2026-09-30","val":0.62,"accn":"0000000000-26-000010","form":"10-Q","filed":"2026-11-07","fp":"Q3"}
                      ]}}
                    }
                  }
                }
                """;
        SecurityMaster security = new SecurityMaster(4663,
                "0x4444444444444444444444444444444444444444", "0001315098", "Roblox Corporation",
                "SEC_COMPANY_FACTS_MAPPING", "https://data.sec.gov/api/xbrl/companyfacts/CIK0001315098.json",
                Instant.parse("2026-12-23T00:00:00Z"), SecurityMaster.QualityStatus.VERIFIED);

        List<FinancialMetricObservation> observations = new SecCompanyFactsNormalizer()
                .normalize(security, JSON.readTree(payload), Instant.parse("2026-12-23T01:00:00Z"));

        assertEquals(2, observations.size());
        assertTrue(observations.stream().noneMatch(item -> item.metric() == FinancialMetricObservation.Metric.REVENUE));
        assertTrue(observations.stream().allMatch(item -> item.periodEnd().equals(java.time.LocalDate.parse("2026-09-30"))));
    }

}
