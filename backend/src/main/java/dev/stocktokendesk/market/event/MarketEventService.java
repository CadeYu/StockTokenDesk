package dev.stocktokendesk.market.event;

import dev.stocktokendesk.catalog.CatalogSearch;
import java.io.InputStream;

import com.fasterxml.jackson.databind.json.JsonMapper;
import dev.stocktokendesk.catalog.CatalogSearch.Candidate;
import dev.stocktokendesk.catalog.CatalogService;
import java.sql.SQLException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
final class MarketEventService {
    record Event(String id, String title, Instant occurredAt, String sourceUrl) {}
    private record Binding(int chainId, String address, String rhjUid) {}
    private record Filing(String accession, LocalDate periodEnd, Instant acceptedAt) {}
    private record Issuer(int chainId, String address, String rhjUid, String cik, List<Filing> filings) {}

    private final Map<Binding, List<Event>> byToken;

    private final CatalogService catalog;

    MarketEventService(CatalogService catalog) throws IOException {
        this.catalog = catalog;
        JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();
        HashMap<Binding,List<Event>> bindings = new HashMap<Binding, List<Event>>();
        try (InputStream input = Objects.requireNonNull(getClass().getResourceAsStream("/events/sec-quarterly-filings.json"))) {
            for (Issuer issuer : mapper.readValue(input, Issuer[].class)) {
                Binding key = new Binding(issuer.chainId(), issuer.address(), issuer.rhjUid());
                List<Event> events = issuer.filings().stream().map(filing -> acceptance(issuer.cik(), filing))
                        .sorted(Comparator.comparing(Event::occurredAt).reversed()).toList();
                if (bindings.putIfAbsent(key, events) != null) throw new IllegalArgumentException("Duplicate token binding");
            }
        }
        byToken = Map.copyOf(bindings);
    }

    List<Event> find(int chainId, String address) {
        try {
            CatalogSearch.Result result = catalog.token(chainId, address);
            return switch (result.status()) {
                case FOUND -> forToken(result.candidates().getFirst());
                case NO_MATCH -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown token");
                case NO_SNAPSHOT -> throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog snapshot unavailable");
            };
        } catch (SQLException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog unavailable", failure);
        }
    }

    private List<Event> forToken(Candidate token) {
        return byToken.getOrDefault(new Binding(token.chainId(), token.contractAddress(), token.rhjUid()), List.of());
    }

    private static Event acceptance(String cik, Filing filing) {
        if (!cik.matches("[1-9][0-9]{0,9}") || !filing.accession().matches("[0-9]{10}-[0-9]{2}-[0-9]{6}")) {
            throw new IllegalArgumentException("Invalid SEC filing identifier");
        }
        String url = "https://www.sec.gov/Archives/edgar/data/%s/%s/%s-index.html"
                .formatted(cik, filing.accession().replace("-", ""), filing.accession());
        return new Event(filing.accession(), "SEC accepted Form 10-Q (quarter ended " + filing.periodEnd() + ")",
                Objects.requireNonNull(filing.acceptedAt()), url);
    }
}
