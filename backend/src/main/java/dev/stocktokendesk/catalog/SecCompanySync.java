package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.catalog.SecCompanyMapper.Target;
import dev.stocktokendesk.catalog.SecCompanySnapshot.Report;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class SecCompanySync {
    private static final String TICKERS_FIELD = "tickers";
    private static final String EXCHANGES_FIELD = "exchanges";
    private static final String CIK_FIELD = "cik";
    private static final String SIC_FIELD = "sic";
    private static final String SIC_DESCRIPTION_FIELD = "sicDescription";
    private static final String WEBSITE_FIELD = "website";
    private static final String FILINGS_FIELD = "filings";
    private static final String RECENT_FILINGS_FIELD = "recent";
    private static final String FORM_FIELD = "form";
    private static final String ACCESSION_NUMBER_FIELD = "accessionNumber";
    private static final String REPORT_DATE_FIELD = "reportDate";
    private static final String FILING_DATE_FIELD = "filingDate";
    private static final String ACCEPTANCE_DATE_TIME_FIELD = "acceptanceDateTime";
    private static final String AMENDMENT_SUFFIX_REGEX = "/A$";
    private static final int REQUEST_INTERVAL_MS = 250;
    private static final int CIK_LENGTH = 10;
    private static final int SIC_LENGTH = 4;
    private static final int MAX_WEBSITE_LENGTH = 512;
    private static final String HTTPS_SCHEME = "https";
    private static final String SEC_ARCHIVE_URL = "https://www.sec.gov/Archives/edgar/data/%d/%s/%s-index.html";
    private static final Pattern CIK = Pattern.compile("[0-9]{" + CIK_LENGTH + "}");
    private static final Pattern SIC = Pattern.compile("[0-9]{" + SIC_LENGTH + "}");
    private static final Pattern ACCESSION = Pattern.compile("[0-9]{10}-[0-9]{2}-[0-9]{6}");
    private static final List<String> RECENT_FILING_FIELDS = List.of(
            FORM_FIELD, ACCESSION_NUMBER_FIELD, REPORT_DATE_FIELD, FILING_DATE_FIELD,
            ACCEPTANCE_DATE_TIME_FIELD);
    private static final Set<String> PERIODIC = Set.of("10-Q", "10-K", "20-F", "40-F");
    private static final Set<String> CURRENT = Set.of("8-K", "6-K");

    static void sync(SecCompanyMapper mapper, SecSubmissionClient client, Clock clock) throws Exception {
        Map<Target, String> exchanges = client.exchanges();
        int saved = 0;
        List<String> failed = new ArrayList<>();
        for (Target target : mapper.targets()) {
            String exchange = exchanges.get(target);
            if (exchange == null || exchange.isBlank()) {
                failed.add(target.ticker() + ": no unique exchange");
                continue;
            }
            Thread.sleep(REQUEST_INTERVAL_MS);
            try {
                JsonNode document = client.submissions(target.cik());
                mapper.save(parse(target, exchange, document, clock.instant()));
                saved++;
            } catch (IOException | DateTimeParseException failure) {
                if (failure instanceof ProviderHttp.Failure provider && (Thread.currentThread().isInterrupted()
                        || provider.reasonCode() == ProviderHttp.Reason.HTTP_RATE_LIMITED || provider.reasonCode() == ProviderHttp.Reason.HTTP_ACCESS_DENIED)) {
                    throw provider;
                }
                failed.add(target.ticker() + ": " + (failure instanceof ProviderHttp.Failure provider
                        ? provider.reason() : "invalid submission"));
            }
        }
        System.out.printf("SEC snapshots saved=%d failed=%d %s%n", saved, failed.size(), failed);
        if (!failed.isEmpty()) throw new IOException("Incomplete SEC snapshot sync: " + failed);
    }

    static SecCompanyMapper.Row parse(Target target, String exchange, JsonNode doc, Instant observed) throws IOException {
        JsonNode tickers = doc.path(TICKERS_FIELD);
        JsonNode exchanges = doc.path(EXCHANGES_FIELD);
        boolean matches = false;
        for (int i = 0; i < tickers.size(); i++) {
            if (target.ticker().equals(tickers.path(i).asText()) && exchange.equalsIgnoreCase(exchanges.path(i).asText())) {
                matches = true;
            }
        }
        if (!matches || !target.cik().equals(doc.path(CIK_FIELD).asText()) || !CIK.matcher(target.cik()).matches()) {
            throw new IOException("SEC identity mismatch");
        }
        String sic = doc.path(SIC_FIELD).asText("");
        String industry = doc.path(SIC_DESCRIPTION_FIELD).asText("").strip().replaceAll("\\s+", " ");
        String website = doc.path(WEBSITE_FIELD).asText("").strip();
        return new SecCompanyMapper.Row(target.cik(), target.ticker(), exchange,
                sic.matches("[0-9]{4}") ? sic : null, industry.isEmpty() ? null : industry,
                safeWebsite(website), SecCompanySnapshot.encode(reports(target.cik(), doc.path(FILINGS_FIELD).path(RECENT_FILINGS_FIELD))), observed);
    }

    private static String safeWebsite(String value) {
        try {
            URI uri = URI.create(value);
            return value.length() <= MAX_WEBSITE_LENGTH && HTTPS_SCHEME.equals(uri.getScheme()) && uri.getHost() != null
                    && uri.getUserInfo() == null ? value : null;
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    private static List<Report> reports(String cik, JsonNode recent) throws IOException {
        int count = recent.path(FORM_FIELD).size();
        for (String key : RECENT_FILING_FIELDS) {
            if (!recent.path(key).isArray() || recent.path(key).size() != count || count == 0) {
                throw new IOException("Invalid SEC filing columns");
            }
        }
        Report periodic = null;
        Report current = null;
        for (int i = 0; i < count; i++) {
            String form = recent.get(FORM_FIELD).get(i).asText();
            String base = form.replaceFirst(AMENDMENT_SUFFIX_REGEX, "");
            if (!PERIODIC.contains(base) && !CURRENT.contains(base)) continue;
            String accession = recent.get(ACCESSION_NUMBER_FIELD).get(i).asText();
            if (!ACCESSION.matcher(accession).matches()) throw new IOException("Invalid accession");
            String url = SEC_ARCHIVE_URL.formatted(Long.parseLong(cik), accession.replace("-", ""), accession);
            String end = recent.get(REPORT_DATE_FIELD).get(i).asText("");
            Report report = new Report(form, LocalDate.parse(recent.get(FILING_DATE_FIELD).get(i).asText()),
                    end.isBlank() ? null : LocalDate.parse(end), Instant.parse(recent.get(ACCEPTANCE_DATE_TIME_FIELD).get(i).asText()),
                    accession, url);
            if (PERIODIC.contains(base)) {
                if (periodic == null || report.acceptedAt().isAfter(periodic.acceptedAt())) periodic = report;
            } else if (current == null || report.acceptedAt().isAfter(current.acceptedAt())) current = report;
        }
        List<Report> latest = new ArrayList<>();
        if (periodic != null) latest.add(periodic);
        if (current != null) latest.add(current);
        latest.sort(Comparator.comparing(Report::acceptedAt).reversed());
        return latest;
    }
}
