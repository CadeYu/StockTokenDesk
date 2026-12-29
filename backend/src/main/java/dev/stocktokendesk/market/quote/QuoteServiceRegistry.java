package dev.stocktokendesk.market.quote;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

public final class QuoteServiceRegistry {
    private final Map<UniswapProtocol, ProtocolQuoteService> services;

    public QuoteServiceRegistry(V3QuoteService v3, V4QuoteService v4) {
        EnumMap<UniswapProtocol, ProtocolQuoteService> configured = new EnumMap<>(UniswapProtocol.class);
        configured.put(UniswapProtocol.V3, v3);
        configured.put(UniswapProtocol.V4, v4);
        services = Collections.unmodifiableMap(configured);
    }

    public QuoteAnchor quote(VerifiedRoute route, QuoteTerms.Direction direction, String amountInRaw, int slippageBps) {
        ProtocolQuoteService service = services.get(route.protocol());
        if (service == null) throw new IllegalArgumentException("No quote service for " + route.protocol().wireName());
        return service.quote(route, direction, amountInRaw, slippageBps);
    }
}
