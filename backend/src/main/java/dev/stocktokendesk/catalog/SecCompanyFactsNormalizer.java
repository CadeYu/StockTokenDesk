package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.HashSet;
import java.util.Set;

final class SecCompanyFactsNormalizer {
    private static final List<String> US_GAAP_REVENUE_TAGS = List.of(
            "RevenueFromContractWithCustomerExcludingAssessedTax", "Revenues", "SalesRevenueNet");
    private static final List<String> US_GAAP_NET_INCOME_TAGS = List.of("NetIncomeLoss", "ProfitLoss");
    private static final List<String> US_GAAP_EPS_TAGS = List.of("EarningsPerShareDiluted", "EarningsPerShareBasic");
    private static final String US_GAAP_OPERATING_INCOME_TAG = "OperatingIncomeLoss";
    private static final List<String> IFRS_REVENUE_TAGS = List.of("Revenue", "RevenueFromContractsWithCustomers");
    private static final List<String> IFRS_NET_INCOME_TAGS = List.of("ProfitLoss", "ProfitLossAttributableToOwnersOfParent");
    private static final List<String> IFRS_EPS_TAGS = List.of(
            "DilutedEarningsLossPerShare", "BasicEarningsLossPerShare", "BasicAndDilutedEarningsLossPerShare");
    private static final String IFRS_OPERATING_INCOME_TAG = "ProfitLossFromOperatingActivities";

    List<FinancialMetricObservation> normalize(SecurityMaster security, JsonNode document, Instant observedAt) {
        Map<FinancialMetricObservation.Metric, List<Fact>> factsByMetric = new HashMap<>();
        collectFacts(factsByMetric, document, "us-gaap", FinancialMetricObservation.Metric.REVENUE,
                US_GAAP_REVENUE_TAGS, false);
        collectFacts(factsByMetric, document, "us-gaap", FinancialMetricObservation.Metric.NET_INCOME,
                US_GAAP_NET_INCOME_TAGS, false);
        collectFacts(factsByMetric, document, "us-gaap", FinancialMetricObservation.Metric.EPS,
                US_GAAP_EPS_TAGS, true);
        collectFacts(factsByMetric, document, "us-gaap", FinancialMetricObservation.Metric.OPERATING_MARGIN,
                List.of(US_GAAP_OPERATING_INCOME_TAG), false);
        collectFacts(factsByMetric, document, "ifrs-full", FinancialMetricObservation.Metric.REVENUE,
                IFRS_REVENUE_TAGS, false);
        collectFacts(factsByMetric, document, "ifrs-full", FinancialMetricObservation.Metric.NET_INCOME,
                IFRS_NET_INCOME_TAGS, false);
        collectFacts(factsByMetric, document, "ifrs-full", FinancialMetricObservation.Metric.EPS,
                IFRS_EPS_TAGS, true);
        collectFacts(factsByMetric, document, "ifrs-full", FinancialMetricObservation.Metric.OPERATING_MARGIN,
                List.of(IFRS_OPERATING_INCOME_TAG), false);

        Set<ReportingPeriod> periods = new HashSet<>();
        for (List<Fact> facts : factsByMetric.values()) {
            for (Fact fact : facts) {
                periods.add(fact.period());
            }
        }
        ReportingPeriod latest = null;
        for (ReportingPeriod period : periods) {
            if (latest == null || period.compareTo(latest) > 0) {
                latest = period;
            }
        }
        Optional<ReportingPeriod> latestPeriod = Optional.ofNullable(latest);
        if (latestPeriod.isEmpty()) return List.of();

        ReportingPeriod period = latestPeriod.get();
        Fact revenue = selectWithinPeriod(factsByMetric, FinancialMetricObservation.Metric.REVENUE, period);
        Fact netIncome = selectWithinPeriod(factsByMetric, FinancialMetricObservation.Metric.NET_INCOME, period);
        Fact eps = selectWithinPeriod(factsByMetric, FinancialMetricObservation.Metric.EPS, period);
        Fact operatingIncome = selectWithinPeriod(factsByMetric, FinancialMetricObservation.Metric.OPERATING_MARGIN, period);

        List<FinancialMetricObservation> observations = new ArrayList<>();
        addReported(observations, security, FinancialMetricObservation.Metric.REVENUE, revenue, observedAt);
        addReported(observations, security, FinancialMetricObservation.Metric.NET_INCOME, netIncome, observedAt);
        addReported(observations, security, FinancialMetricObservation.Metric.EPS, eps, observedAt);
        addOperatingMargin(observations, security, revenue, operatingIncome, observedAt);
        return observations;
    }

    private static void collectFacts(Map<FinancialMetricObservation.Metric, List<Fact>> factsByMetric,
                                     JsonNode document, String namespace,
                                     FinancialMetricObservation.Metric metric, List<String> tags, boolean perShare) {
        List<Fact> facts = factsByMetric.computeIfAbsent(metric, ignored -> new ArrayList<>());
        for (String tag : tags) {
            JsonNode units = document.path("facts").path(namespace).path(tag).path("units");
            if (!units.isObject()) continue;
            for (java.util.Iterator<String> names = units.fieldNames(); names.hasNext();) {
                String unit = names.next();
                JsonNode factsNode = units.path(unit);
                if (!factsNode.isArray()) continue;
                for (JsonNode factNode : factsNode) {
                    Fact candidate = parseFact(namespace, tag, unit, factNode, perShare);
                    if (candidate != null && isQuarterOrAnnual(candidate)) facts.add(candidate);
                }
            }
        }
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
        int namespaceComparison = Integer.compare(left.namespacePriority(), right.namespacePriority());
        return namespaceComparison != 0 ? namespaceComparison : left.orderKey().compareTo(right.orderKey());
    }

    private static Fact parseFact(String namespace, String tag, String unit, JsonNode fact, boolean perShare) {
        if (!fact.has("val") || !fact.has("end") || !fact.has("filed") || !fact.has("form")) return null;
        if (!(fact.has("start") || perShare)) return null;
        try {
            LocalDate end = LocalDate.parse(fact.path("end").asText());
            LocalDate start = fact.has("start") ? LocalDate.parse(fact.path("start").asText()) : end;
            return new Fact(namespace, tag, unit, new BigDecimal(fact.path("val").asText()), start, end,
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
                SecDataSource.COMPANY_FACTS.key(), FinancialMetricObservation.SourceType.REPORTED, fact.tag(),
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
                revenue.start(), revenue.end(), revenue.fiscalPeriod(), SecDataSource.COMPANY_FACTS.key(),
                FinancialMetricObservation.SourceType.DERIVED, operatingIncome.tag() + "/" + revenue.tag(),
                operatingIncome.accessionNumber(), security.sourceUrl(), observedAt, FinancialMetricObservation.QualityStatus.VERIFIED));
    }


    private record ReportingPeriod(LocalDate end, String fiscalPeriod, String formFamily) implements Comparable<ReportingPeriod> {
        @Override
        public int compareTo(ReportingPeriod other) {
            int endOrder = end.compareTo(other.end);
            if (endOrder != 0) return endOrder;
            if (quarterly() != other.quarterly()) return quarterly() ? 1 : -1;
            int fiscalPeriodOrder = fiscalPeriodValue().compareTo(other.fiscalPeriodValue());
            if (fiscalPeriodOrder != 0) return fiscalPeriodOrder;
            return formFamily.compareTo(other.formFamily);
        }

        private boolean quarterly() {
            return "10-Q".equals(formFamily);
        }

        private String fiscalPeriodValue() {
            return fiscalPeriod == null ? "" : fiscalPeriod;
        }
    }

    private record Fact(String namespace, String tag, String unit, BigDecimal value, LocalDate start, LocalDate end,
                        String fiscalPeriod, String form, String filed, String accessionNumber) {
        ReportingPeriod period() {
            return new ReportingPeriod(end, fiscalPeriod, formFamily());
        }

        int namespacePriority() {
            return "us-gaap".equals(namespace) ? 1 : 0;
        }

        String orderKey() {
            return filed + "|" + tag;
        }

        private String formFamily() {
            if (form == null) return "";
            if (form.startsWith("10-Q")) return "10-Q";
            if (form.startsWith("10-K")) return "10-K";
            if (form.startsWith("20-F")) return "20-F";
            return form;
        }
    }
}
