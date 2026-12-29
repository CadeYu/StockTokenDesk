package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record SecCompanySnapshot(String cik, String exchange, String sic, String sector, String industry,
                                 String website, List<Report> reports, Instant observedAt, String sourceUrl) {
    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();

    public record Report(String form, LocalDate filed, LocalDate periodEnd, Instant acceptedAt,
                         String accession, String sourceUrl) {}

    static String encode(List<Report> reports) throws JsonProcessingException {
        return JSON.writeValueAsString(reports);
    }

    static SecCompanySnapshot from(SecCompanyMapper.Row row) {
        try {
            return new SecCompanySnapshot(row.cik(), row.exchange(), row.sic(), sector(row.sic()), row.industry(),
                    row.website(), List.of(JSON.readValue(row.reports(), Report[].class)), row.observedAt(),
                    "https://data.sec.gov/submissions/CIK" + row.cik() + ".json");
        } catch (JsonProcessingException invalid) {
            throw new IllegalStateException("Invalid stored SEC reports for " + row.cik(), invalid);
        }
    }

    // Local SIC divisions, not GICS sectors or an SEC endorsement of our labels.
    static String sector(String sic) {
        return SicSector.from(sic);
    }

}
