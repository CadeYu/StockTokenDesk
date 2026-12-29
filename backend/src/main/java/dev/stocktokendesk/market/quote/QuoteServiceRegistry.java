package dev.stocktokendesk.market.quote;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class QuoteServiceRegistry {
    private final Map<UniswapProtocol, ProtocolQuoteService> services;

    public QuoteServiceRegistry(V3QuoteService v3, V4QuoteService v4) {
        this(Map.of(UniswapProtocol.V3, v3, UniswapProtocol.V4, v4));
    }

    public QuoteServiceRegistry(Map<UniswapProtocol, ? extends ProtocolQuoteService> configured) {
        Objects.requireNonNull(configured, QuoteMessages.configuredQuoteServicesRequired());
        EnumMap<UniswapProtocol, ProtocolQuoteService> servicesByProtocol = new EnumMap<>(UniswapProtocol.class);
        configured.forEach((protocol, service) -> servicesByProtocol.put(protocol,
                Objects.requireNonNull(service, QuoteMessages.quoteServiceRequired(protocol.wireName()))));
        services = Collections.unmodifiableMap(servicesByProtocol);
    }

    public QuoteAnchor quote(VerifiedRoute route, QuoteTerms.Direction direction, String amountInRaw, int slippageBps) {
        ProtocolQuoteService service = services.get(route.protocol());
        if (service == null) throw new IllegalArgumentException(QuoteMessages.quoteServiceNotFound(route.protocol().wireName()));
        return service.quote(route, direction, amountInRaw, slippageBps);
    }
}
