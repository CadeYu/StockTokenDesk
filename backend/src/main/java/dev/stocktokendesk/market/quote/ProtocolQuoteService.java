package dev.stocktokendesk.market.quote;

public interface ProtocolQuoteService {
    QuoteAnchor quote(VerifiedRoute route, QuoteTerms.Direction direction, String amountInRaw, int slippageBps);
}
