package dev.stocktokendesk.market.event;

import com.fasterxml.jackson.databind.json.JsonMapper;
import dev.stocktokendesk.catalog.CatalogSearch.Candidate;
import dev.stocktokendesk.catalog.CatalogService;
import dev.stocktokendesk.catalog.SecUrls;
import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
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
    private static final String FILINGS_RESOURCE = "/events/sec-quarterly-filings.json";

    record Event(String id, String title, Instant occurredAt, String sourceUrl) {}
    private record Binding(int chainId, String address, String rhjUid) {}
    private record Filing(String accession, LocalDate periodEnd, Instant acceptedAt) {}
    private record Issuer(int chainId, String address, String rhjUid, String cik, List<Filing> filings) {}

    private final Map<Binding, List<Event>> byToken;

    private final CatalogService catalog;

    MarketEventService(CatalogService catalog) throws IOException {
        this.catalog = catalog;
        JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();
        Map<Binding, List<Event>> bindings = new HashMap<>();
        try (InputStream input = Objects.requireNonNull(getClass().getResourceAsStream(FILINGS_RESOURCE))) {
            for (Issuer issuer : mapper.readValue(input, Issuer[].class)) {
                Binding key = new Binding(issuer.chainId(), issuer.address(), issuer.rhjUid());
                List<Event> events = new java.util.ArrayList<>();
                for (Filing filing : issuer.filings()) events.add(acceptance(issuer.cik(), filing));
                events.sort(Comparator.comparing(Event::occurredAt).reversed());
                events = List.copyOf(events);
                if (bindings.putIfAbsent(key, events) != null) throw new IllegalArgumentException(MarketEventMessages.DUPLICATE_TOKEN_BINDING);
            }
        }
        byToken = Map.copyOf(bindings);
    }

    List<Event> find(int chainId, String address) throws SQLException {
        Candidate token = catalog.requireToken(chainId, address);
        return byToken.getOrDefault(new Binding(token.chainId(), token.contractAddress(), token.rhjUid()), List.of());
    }

    private static Event acceptance(String cik, Filing filing) {
        String url = SecUrls.filingIndex(cik, filing.accession());
        return new Event(filing.accession(), MarketEventMessages.SEC_QUARTERLY_FILING_TITLE_PREFIX + filing.periodEnd()
                        + MarketEventMessages.SEC_QUARTERLY_FILING_TITLE_SUFFIX,
                Objects.requireNonNull(filing.acceptedAt()), url);
    }
}
