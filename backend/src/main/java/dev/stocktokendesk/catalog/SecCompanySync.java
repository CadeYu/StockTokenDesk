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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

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
    private static final int REQUEST_INTERVAL_MS = 250;
    private static final int MAX_WEBSITE_LENGTH = 512;
    private static final String HTTPS_SCHEME = "https";
    private static final List<String> RECENT_FILING_FIELDS = List.of(
            FORM_FIELD, ACCESSION_NUMBER_FIELD, REPORT_DATE_FIELD, FILING_DATE_FIELD,
            ACCEPTANCE_DATE_TIME_FIELD);

    static void sync(SecCompanyMapper mapper, SecSubmissionClient client, Clock clock) throws Exception {
        Map<SecSubmissionClient.Listing, String> exchanges = client.exchanges();
        int saved = 0;
        List<String> failed = new ArrayList<>();
        for (Target target : mapper.targets()) {
            String exchange = exchanges.get(new SecSubmissionClient.Listing(target.cik(), target.ticker()));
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
                        ? provider.reason() : SecMessages.INVALID_SUBMISSION));
            }
        }
        System.out.printf("SEC snapshots saved=%d failed=%d %s%n", saved, failed.size(), failed);
        if (!failed.isEmpty()) throw new IOException(SecMessages.incompleteSnapshotSync(failed));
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
        if (!matches || !SecIdentifierFormat.isCik(target.cik()) || !target.cik().equals(doc.path(CIK_FIELD).asText())) {
            throw new IOException(SecMessages.IDENTITY_MISMATCH);
        }
        String sic = doc.path(SIC_FIELD).asText("");
        String industry = doc.path(SIC_DESCRIPTION_FIELD).asText("").strip().replaceAll("\\s+", " ");
        String website = doc.path(WEBSITE_FIELD).asText("").strip();
        return new SecCompanyMapper.Row(target.cik(), target.ticker(), exchange,
                SecIdentifierFormat.isSic(sic) ? sic : null, industry.isEmpty() ? null : industry,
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
                throw new IOException(SecMessages.INVALID_FILING_COLUMNS);
            }
        }
        EnumMap<SecFilingForm.Category, Report> latest = new EnumMap<>(SecFilingForm.Category.class);
        for (int i = 0; i < count; i++) {
            String form = recent.get(FORM_FIELD).get(i).asText();
            SecFilingForm filing = SecFilingForm.forReport(form);
            if (filing == null) continue;
            String accession = recent.get(ACCESSION_NUMBER_FIELD).get(i).asText();
            String url;
            try {
                url = SecUrls.filingIndex(Long.toString(Long.parseLong(cik)), accession);
            } catch (IllegalArgumentException invalid) {
                throw new IOException(SecMessages.INVALID_FILING_IDENTIFIER, invalid);
            }
            String end = recent.get(REPORT_DATE_FIELD).get(i).asText("");
            Report report = new Report(form, LocalDate.parse(recent.get(FILING_DATE_FIELD).get(i).asText()),
                    end.isBlank() ? null : LocalDate.parse(end), Instant.parse(recent.get(ACCEPTANCE_DATE_TIME_FIELD).get(i).asText()),
                    accession, url);
            latest.merge(filing.category(), report, (previous, candidate) ->
                    candidate.acceptedAt().isAfter(previous.acceptedAt()) ? candidate : previous);
        }
        List<Report> result = new ArrayList<>(latest.values());
        result.sort(Comparator.comparing(Report::acceptedAt).reversed());
        return List.copyOf(result);
    }
}
