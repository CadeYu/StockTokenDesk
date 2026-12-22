package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SecCompanyFactsNormalizer {
    private static final List<String> REVENUE_TAGS = List.of(
            "RevenueFromContractWithCustomerExcludingAssessedTax", "Revenues", "SalesRevenueNet");
    private static final List<String> NET_INCOME_TAGS = List.of("NetIncomeLoss", "ProfitLoss");
    private static final List<String> EPS_TAGS = List.of("EarningsPerShareDiluted", "EarningsPerShareBasic");
    private static final String OPERATING_INCOME_TAG = "OperatingIncomeLoss";

    List<FinancialMetricObservation> normalize(SecurityMaster security, JsonNode document, Instant observedAt) {
        Map<MetricKey, Fact> selected = new HashMap<>();
        selectLatest(selected, document, FinancialMetricObservation.Metric.REVENUE, REVENUE_TAGS, false);
        selectLatest(selected, document, FinancialMetricObservation.Metric.NET_INCOME, NET_INCOME_TAGS, false);
        selectLatest(selected, document, FinancialMetricObservation.Metric.EPS, EPS_TAGS, true);
        selectLatest(selected, document, FinancialMetricObservation.Metric.OPERATING_MARGIN,
                List.of(OPERATING_INCOME_TAG), false);

        List<FinancialMetricObservation> observations = new ArrayList<>();
        Fact revenue = selected.get(new MetricKey(FinancialMetricObservation.Metric.REVENUE));
        Fact netIncome = selected.get(new MetricKey(FinancialMetricObservation.Metric.NET_INCOME));
        Fact eps = selected.get(new MetricKey(FinancialMetricObservation.Metric.EPS));
        Fact operatingIncome = selected.get(new MetricKey(FinancialMetricObservation.Metric.OPERATING_MARGIN));
        addReported(observations, security, FinancialMetricObservation.Metric.REVENUE, revenue, observedAt);
        addReported(observations, security, FinancialMetricObservation.Metric.NET_INCOME, netIncome, observedAt);
        addReported(observations, security, FinancialMetricObservation.Metric.EPS, eps, observedAt);
        addOperatingMargin(observations, security, revenue, operatingIncome, observedAt);
        return observations;
    }

    private static void selectLatest(Map<MetricKey, Fact> selected, JsonNode document,
                                     FinancialMetricObservation.Metric metric, List<String> tags, boolean perShare) {
        for (String tag : tags) {
            JsonNode units = document.path("facts").path("us-gaap").path(tag).path("units");
            if (!units.isObject()) continue;
            for (java.util.Iterator<String> names = units.fieldNames(); names.hasNext();) {
                String unit = names.next();
                JsonNode facts = units.path(unit);
                if (!facts.isArray()) continue;
                for (JsonNode fact : facts) {
                    Fact candidate = parseFact(tag, unit, fact, perShare);
                    if (candidate == null || !isQuarterOrAnnual(candidate)) continue;
                    MetricKey key = new MetricKey(metric);
                    Fact existing = selected.get(key);
                    if (existing == null || candidate.orderAfter(existing)) selected.put(key, candidate);
                }
            }
            if (selected.containsKey(new MetricKey(metric))) return;
        }
    }

    private static Fact parseFact(String tag, String unit, JsonNode fact, boolean perShare) {
        if (!fact.has("val") || !fact.has("end") || !fact.has("filed") || !fact.has("form")) return null;
        if (!(fact.has("start") || perShare)) return null;
        try {
            LocalDate end = LocalDate.parse(fact.path("end").asText());
            LocalDate start = fact.has("start") ? LocalDate.parse(fact.path("start").asText()) : end;
            return new Fact(tag, unit, new BigDecimal(fact.path("val").asText()), start, end,
                    fact.path("fp").asText(null), fact.path("form").asText(), fact.path("filed").asText(),
                    fact.path("accn").asText(null));
        } catch (RuntimeException invalid) {
            return null;
        }
    }

    private static boolean isQuarterOrAnnual(Fact fact) {
        return "10-Q".equals(fact.form()) || "10-K".equals(fact.form())
                || "20-F".equals(fact.form()) || "20-F/A".equals(fact.form());
    }

    private static void addReported(List<FinancialMetricObservation> observations, SecurityMaster security,
                                    FinancialMetricObservation.Metric metric, Fact fact, Instant observedAt) {
        if (fact == null) return;
        observations.add(new FinancialMetricObservation(security.chainId(), security.contractAddress(), metric,
                fact.value().toPlainString(), fact.unit(), fact.start(), fact.end(), fact.fiscalPeriod(),
                "SEC_COMPANY_FACTS", FinancialMetricObservation.SourceType.REPORTED, fact.tag(),
                fact.accessionNumber(), security.sourceUrl(), observedAt, FinancialMetricObservation.QualityStatus.VERIFIED));
    }

    private static void addOperatingMargin(List<FinancialMetricObservation> observations, SecurityMaster security,
                                           Fact revenue, Fact operatingIncome, Instant observedAt) {
        if (revenue == null || operatingIncome == null || revenue.value().compareTo(BigDecimal.ZERO) == 0) return;
        if (!revenue.start().equals(operatingIncome.start()) || !revenue.end().equals(operatingIncome.end())) return;
        BigDecimal margin = operatingIncome.value().divide(revenue.value(), 8, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
        observations.add(new FinancialMetricObservation(security.chainId(), security.contractAddress(),
                FinancialMetricObservation.Metric.OPERATING_MARGIN, margin.stripTrailingZeros().toPlainString(), "%",
                revenue.start(), revenue.end(), revenue.fiscalPeriod(), "SEC_COMPANY_FACTS",
                FinancialMetricObservation.SourceType.DERIVED, operatingIncome.tag() + "/" + revenue.tag(),
                operatingIncome.accessionNumber(), security.sourceUrl(), observedAt, FinancialMetricObservation.QualityStatus.VERIFIED));
    }

    private record MetricKey(FinancialMetricObservation.Metric metric) {}

    private record Fact(String tag, String unit, BigDecimal value, LocalDate start, LocalDate end,
                        String fiscalPeriod, String form, String filed, String accessionNumber) {
        boolean orderAfter(Fact other) {
            if (quarterly() != other.quarterly()) return quarterly();
            if (!end.equals(other.end())) return end.isAfter(other.end());
            int filedOrder = filed.compareTo(other.filed());
            return filedOrder > 0;
        }

        boolean quarterly() {
            long days = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1;
            return "10-Q".equals(form) && days >= 45 && days <= 130;
        }
    }
}
