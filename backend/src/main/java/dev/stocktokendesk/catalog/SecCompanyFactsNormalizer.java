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
    private static final int PERCENT_SCALE = 8;
    private static final BigDecimal PERCENT_MULTIPLIER = BigDecimal.valueOf(100);
    private static final List<FactDefinition> FACT_DEFINITIONS = List.of(
            new FactDefinition(XbrlNamespace.US_GAAP, FinancialMetricObservation.Metric.REVENUE,
                    List.of("RevenueFromContractWithCustomerExcludingAssessedTax", "Revenues", "SalesRevenueNet"), false),
            new FactDefinition(XbrlNamespace.US_GAAP, FinancialMetricObservation.Metric.NET_INCOME,
                    List.of("NetIncomeLoss", "ProfitLoss"), false),
            new FactDefinition(XbrlNamespace.US_GAAP, FinancialMetricObservation.Metric.EPS,
                    List.of("EarningsPerShareDiluted", "EarningsPerShareBasic"), true),
            new FactDefinition(XbrlNamespace.US_GAAP, FinancialMetricObservation.Metric.OPERATING_MARGIN,
                    List.of("OperatingIncomeLoss"), false),
            new FactDefinition(XbrlNamespace.IFRS_FULL, FinancialMetricObservation.Metric.REVENUE,
                    List.of("Revenue", "RevenueFromContractsWithCustomers"), false),
            new FactDefinition(XbrlNamespace.IFRS_FULL, FinancialMetricObservation.Metric.NET_INCOME,
                    List.of("ProfitLoss", "ProfitLossAttributableToOwnersOfParent"), false),
            new FactDefinition(XbrlNamespace.IFRS_FULL, FinancialMetricObservation.Metric.EPS,
                    List.of("DilutedEarningsLossPerShare", "BasicEarningsLossPerShare",
                            "BasicAndDilutedEarningsLossPerShare"), true),
            new FactDefinition(XbrlNamespace.IFRS_FULL, FinancialMetricObservation.Metric.OPERATING_MARGIN,
                    List.of("ProfitLossFromOperatingActivities"), false));

    List<FinancialMetricObservation> normalize(SecurityMaster security, JsonNode document, Instant observedAt) {
        Map<FinancialMetricObservation.Metric, List<Fact>> factsByMetric = new HashMap<>();
        for (FactDefinition definition : FACT_DEFINITIONS) {
            collectFacts(factsByMetric, document, definition);
        }

        ReportingPeriod latestPeriod = latestPeriod(factsByMetric);
        if (latestPeriod == null) {
            return List.of();
        }

        Fact revenue = selectWithinPeriod(factsByMetric, FinancialMetricObservation.Metric.REVENUE, latestPeriod);
        Fact netIncome = selectWithinPeriod(factsByMetric, FinancialMetricObservation.Metric.NET_INCOME, latestPeriod);
        Fact eps = selectWithinPeriod(factsByMetric, FinancialMetricObservation.Metric.EPS, latestPeriod);
        Fact operatingIncome = selectWithinPeriod(factsByMetric,
                FinancialMetricObservation.Metric.OPERATING_MARGIN, latestPeriod);

        List<FinancialMetricObservation> observations = new ArrayList<>();
        addReported(observations, security, FinancialMetricObservation.Metric.REVENUE, revenue, observedAt);
        addReported(observations, security, FinancialMetricObservation.Metric.NET_INCOME, netIncome, observedAt);
        addReported(observations, security, FinancialMetricObservation.Metric.EPS, eps, observedAt);
        addOperatingMargin(observations, security, revenue, operatingIncome, observedAt);
        return observations;
    }

    private static void collectFacts(Map<FinancialMetricObservation.Metric, List<Fact>> factsByMetric,
            JsonNode document, FactDefinition definition) {
        List<Fact> facts = factsByMetric.computeIfAbsent(definition.metric(), ignored -> new ArrayList<>());
        for (String tag : definition.tags()) {
            JsonNode units = document.path("facts").path(definition.namespace().path()).path(tag).path("units");
            if (!units.isObject()) {
                continue;
            }
            for (java.util.Iterator<String> names = units.fieldNames(); names.hasNext();) {
                String unit = names.next();
                JsonNode factsNode = units.path(unit);
                if (!factsNode.isArray()) {
                    continue;
                }
                for (JsonNode factNode : factsNode) {
                    Fact candidate = parseFact(definition.namespace(), tag, unit, factNode, definition.perShare());
                    if (candidate != null) {
                        facts.add(candidate);
                    }
                }
            }
        }
    }

    private static ReportingPeriod latestPeriod(Map<FinancialMetricObservation.Metric, List<Fact>> factsByMetric) {
        ReportingPeriod latest = null;
        for (List<Fact> facts : factsByMetric.values()) {
            for (Fact fact : facts) {
                ReportingPeriod period = fact.period();
                if (latest == null || period.compareTo(latest) > 0) {
                    latest = period;
                }
            }
        }
        return latest;
    }

    private static Fact selectWithinPeriod(Map<FinancialMetricObservation.Metric, List<Fact>> factsByMetric,
            FinancialMetricObservation.Metric metric, ReportingPeriod period) {
        Fact selected = null;
        for (Fact fact : factsByMetric.getOrDefault(metric, List.of())) {
            if (!fact.period().equals(period)) {
                continue;
            }
            if (selected == null || compareFactPriority(fact, selected) > 0) {
                selected = fact;
            }
        }
        return selected;
    }

    private static int compareFactPriority(Fact left, Fact right) {
        int namespaceComparison = Integer.compare(left.namespace().priority(), right.namespace().priority());
        return namespaceComparison != 0 ? namespaceComparison : left.orderKey().compareTo(right.orderKey());
    }

    private static Fact parseFact(XbrlNamespace namespace, String tag, String unit, JsonNode fact, boolean perShare) {
        if (!fact.has("val") || !fact.has("end") || !fact.has("filed") || !fact.has("form")) {
            return null;
        }
        if (!(fact.has("start") || perShare)) {
            return null;
        }
        FilingForm form = FilingForm.parse(fact.path("form").asText());
        if (form == null) {
            return null;
        }
        try {
            LocalDate end = LocalDate.parse(fact.path("end").asText());
            LocalDate start = fact.has("start") ? LocalDate.parse(fact.path("start").asText()) : end;
            return new Fact(namespace, tag, unit, new BigDecimal(fact.path("val").asText()), start, end,
                    fact.path("fp").asText(null), form, fact.path("filed").asText(),
                    fact.path("accn").asText(null));
        } catch (RuntimeException invalid) {
            return null;
        }
    }

    private static void addReported(List<FinancialMetricObservation> observations, SecurityMaster security,
            FinancialMetricObservation.Metric metric, Fact fact, Instant observedAt) {
        if (fact == null) {
            return;
        }
        observations.add(new FinancialMetricObservation(security.chainId(), security.contractAddress(), metric,
                fact.value().toPlainString(), fact.unit(), fact.start(), fact.end(), fact.fiscalPeriod(),
                SecDataSource.COMPANY_FACTS.key(), FinancialMetricObservation.SourceType.REPORTED, fact.tag(),
                fact.accessionNumber(), security.sourceUrl(), observedAt, FinancialMetricObservation.QualityStatus.VERIFIED));
    }

    private static void addOperatingMargin(List<FinancialMetricObservation> observations, SecurityMaster security,
            Fact revenue, Fact operatingIncome, Instant observedAt) {
        if (revenue == null || operatingIncome == null || revenue.value().compareTo(BigDecimal.ZERO) == 0) {
            return;
        }
        if (!revenue.start().equals(operatingIncome.start()) || !revenue.end().equals(operatingIncome.end())) {
            return;
        }
        BigDecimal margin = operatingIncome.value().divide(revenue.value(), PERCENT_SCALE, RoundingMode.HALF_UP)
                .multiply(PERCENT_MULTIPLIER);
        observations.add(new FinancialMetricObservation(security.chainId(), security.contractAddress(),
                FinancialMetricObservation.Metric.OPERATING_MARGIN, margin.stripTrailingZeros().toPlainString(), "%",
                revenue.start(), revenue.end(), revenue.fiscalPeriod(), SecDataSource.COMPANY_FACTS.key(),
                FinancialMetricObservation.SourceType.DERIVED, operatingIncome.tag() + "/" + revenue.tag(),
                operatingIncome.accessionNumber(), security.sourceUrl(), observedAt,
                FinancialMetricObservation.QualityStatus.VERIFIED));
    }

    private enum XbrlNamespace {
        US_GAAP("us-gaap", 1),
        IFRS_FULL("ifrs-full", 0);

        private final String path;
        private final int priority;

        XbrlNamespace(String path, int priority) {
            this.path = path;
            this.priority = priority;
        }

        String path() {
            return path;
        }

        int priority() {
            return priority;
        }
    }

    private enum FilingForm {
        QUARTERLY("10-Q", "10-Q", true),
        ANNUAL("10-K", "10-K", false),
        FOREIGN_ANNUAL("20-F", "20-F", false),
        FOREIGN_ANNUAL_AMENDED("20-F/A", "20-F", false);

        private final String value;
        private final String family;
        private final boolean quarterly;

        FilingForm(String value, String family, boolean quarterly) {
            this.value = value;
            this.family = family;
            this.quarterly = quarterly;
        }

        static FilingForm parse(String value) {
            for (FilingForm candidate : values()) {
                if (candidate.value.equals(value)) {
                    return candidate;
                }
            }
            return null;
        }

        String family() {
            return family;
        }

        boolean quarterly() {
            return quarterly;
        }
    }

    private record FactDefinition(XbrlNamespace namespace, FinancialMetricObservation.Metric metric,
            List<String> tags, boolean perShare) {
    }

    private record ReportingPeriod(LocalDate end, String fiscalPeriod, String formFamily, boolean quarterly)
            implements Comparable<ReportingPeriod> {
        @Override
        public int compareTo(ReportingPeriod other) {
            int endOrder = end.compareTo(other.end);
            if (endOrder != 0) {
                return endOrder;
            }
            if (quarterly != other.quarterly) {
                return quarterly ? 1 : -1;
            }
            int fiscalPeriodOrder = fiscalPeriodValue().compareTo(other.fiscalPeriodValue());
            if (fiscalPeriodOrder != 0) {
                return fiscalPeriodOrder;
            }
            return formFamily.compareTo(other.formFamily);
        }

        private String fiscalPeriodValue() {
            return fiscalPeriod == null ? "" : fiscalPeriod;
        }
    }

    private record Fact(XbrlNamespace namespace, String tag, String unit, BigDecimal value, LocalDate start,
            LocalDate end, String fiscalPeriod, FilingForm form, String filed, String accessionNumber) {
        ReportingPeriod period() {
            return new ReportingPeriod(end, fiscalPeriod, form.family(), form.quarterly());
        }

        String orderKey() {
            return filed + "|" + tag;
        }
    }
}
