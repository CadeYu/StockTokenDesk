package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.catalog.FinancialMetricObservation.Metric;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class SecCompanyFactsNormalizer {
    private static final String FACTS = "facts";
    private static final String UNITS = "units";
    private static final String VALUE = "val";
    private static final String START = "start";
    private static final String END = "end";
    private static final String FILED = "filed";
    private static final String FORM = "form";
    private static final String FISCAL_PERIOD = "fp";
    private static final String ACCESSION = "accn";
    private static final String PERCENT_UNIT = "%";
    private static final int PERCENT_SCALE = 8;
    private static final BigDecimal PERCENT_MULTIPLIER = BigDecimal.valueOf(100);
    private static final List<FactDefinition> FACT_DEFINITIONS = List.of(
            new FactDefinition(XbrlNamespace.US_GAAP, Metric.REVENUE,
                    List.of("RevenueFromContractWithCustomerExcludingAssessedTax", "Revenues", "SalesRevenueNet")),
            new FactDefinition(XbrlNamespace.US_GAAP, Metric.NET_INCOME,
                    List.of("NetIncomeLoss", "ProfitLoss")),
            new FactDefinition(XbrlNamespace.US_GAAP, Metric.EPS,
                    List.of("EarningsPerShareDiluted", "EarningsPerShareBasic")),
            new FactDefinition(XbrlNamespace.US_GAAP, Metric.OPERATING_MARGIN,
                    List.of("OperatingIncomeLoss")),
            new FactDefinition(XbrlNamespace.IFRS_FULL, Metric.REVENUE,
                    List.of("Revenue", "RevenueFromContractsWithCustomers")),
            new FactDefinition(XbrlNamespace.IFRS_FULL, Metric.NET_INCOME,
                    List.of("ProfitLoss", "ProfitLossAttributableToOwnersOfParent")),
            new FactDefinition(XbrlNamespace.IFRS_FULL, Metric.EPS,
                    List.of("DilutedEarningsLossPerShare", "BasicEarningsLossPerShare",
                            "BasicAndDilutedEarningsLossPerShare")),
            new FactDefinition(XbrlNamespace.IFRS_FULL, Metric.OPERATING_MARGIN,
                    List.of("ProfitLossFromOperatingActivities")));

    List<FinancialMetricObservation> normalize(SecurityMaster security, JsonNode document, Instant observedAt) {
        LatestFacts latest = new LatestFacts();
        JsonNode facts = document.path(FACTS);
        for (FactDefinition definition : FACT_DEFINITIONS) {
            definition.collect(facts.path(definition.namespace().path()), latest);
        }

        List<FinancialMetricObservation> observations = new ArrayList<>();
        Fact revenue = latest.get(Metric.REVENUE);
        addReported(observations, security, Metric.REVENUE, revenue, observedAt);
        addReported(observations, security, Metric.NET_INCOME, latest.get(Metric.NET_INCOME), observedAt);
        addReported(observations, security, Metric.EPS, latest.get(Metric.EPS), observedAt);
        addOperatingMargin(observations, security, revenue, latest.get(Metric.OPERATING_MARGIN), observedAt);
        return observations;
    }

    private static final class LatestFacts {
        private final EnumMap<Metric, Fact> selected = new EnumMap<>(Metric.class);
        private ReportingPeriod latest;

        void accept(Metric metric, Fact fact) {
            ReportingPeriod period = fact.period();
            if (latest == null || period.compareTo(latest) > 0) {
                latest = period;
                selected.clear();
            }
            if (!period.equals(latest)) return;
            Fact previous = selected.get(metric);
            if (previous == null || compareFactPriority(fact, previous) > 0) selected.put(metric, fact);
        }

        Fact get(Metric metric) {
            return selected.get(metric);
        }
    }

    private static int compareFactPriority(Fact left, Fact right) {
        int namespaceComparison = Integer.compare(left.namespace().priority(), right.namespace().priority());
        return namespaceComparison != 0 ? namespaceComparison : left.orderKey().compareTo(right.orderKey());
    }

    private static Fact parseFact(FactDefinition definition, String tag, String unit, JsonNode fact) {
        if (!fact.has(VALUE) || !fact.has(END) || !fact.has(FILED)) return null;
        if (!fact.has(START) && definition.metric() != Metric.EPS) return null;
        SecFilingForm form = SecFilingForm.forFacts(fact.path(FORM).asText());
        if (form == null) return null;
        try {
            LocalDate end = LocalDate.parse(fact.path(END).asText());
            LocalDate start = fact.has(START) ? LocalDate.parse(fact.path(START).asText()) : end;
            return new Fact(definition.namespace(), tag, unit, new BigDecimal(fact.path(VALUE).asText()), start, end,
                    fact.path(FISCAL_PERIOD).asText(null), form, fact.path(FILED).asText(),
                    fact.path(ACCESSION).asText(null));
        } catch (DateTimeParseException | NumberFormatException invalid) {
            return null;
        }
    }

    private static void addReported(List<FinancialMetricObservation> observations, SecurityMaster security,
            Metric metric, Fact fact, Instant observedAt) {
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
                Metric.OPERATING_MARGIN, margin.stripTrailingZeros().toPlainString(), PERCENT_UNIT,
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

    private record FactDefinition(XbrlNamespace namespace, Metric metric, List<String> tags) {
        void collect(JsonNode taxonomy, LatestFacts latest) {
            for (String tag : tags) {
                for (Map.Entry<String, JsonNode> unit : taxonomy.path(tag).path(UNITS).properties()) {
                    if (!unit.getValue().isArray()) continue;
                    for (JsonNode node : unit.getValue()) {
                        Fact candidate = parseFact(this, tag, unit.getKey(), node);
                        if (candidate != null) latest.accept(metric, candidate);
                    }
                }
            }
        }
    }

    private record ReportingPeriod(LocalDate end, String fiscalPeriod, SecFilingForm form)
            implements Comparable<ReportingPeriod> {
        @Override
        public int compareTo(ReportingPeriod other) {
            int endOrder = end.compareTo(other.end);
            if (endOrder != 0) {
                return endOrder;
            }
            int frequencyOrder = Boolean.compare(form == SecFilingForm.QUARTERLY, other.form == SecFilingForm.QUARTERLY);
            if (frequencyOrder != 0) return frequencyOrder;
            int fiscalPeriodOrder = fiscalPeriodValue().compareTo(other.fiscalPeriodValue());
            if (fiscalPeriodOrder != 0) {
                return fiscalPeriodOrder;
            }
            return form.code().compareTo(other.form.code());
        }

        private String fiscalPeriodValue() {
            return fiscalPeriod == null ? "" : fiscalPeriod;
        }
    }

    private record Fact(XbrlNamespace namespace, String tag, String unit, BigDecimal value, LocalDate start,
            LocalDate end, String fiscalPeriod, SecFilingForm form, String filed, String accessionNumber) {
        ReportingPeriod period() {
            return new ReportingPeriod(end, fiscalPeriod, form);
        }

        String orderKey() {
            return filed + "|" + tag;
        }
    }
}
