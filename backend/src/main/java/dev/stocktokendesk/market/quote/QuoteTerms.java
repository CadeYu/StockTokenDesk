package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import java.math.BigInteger;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class QuoteTerms {
    private static final int BASIS_POINTS_PER_UNIT = 10_000;
    enum PreviewKind { V3_EXACT_INPUT_PREVIEW, V4_EXACT_INPUT_PREVIEW }
    public enum Direction { BUY, SELL }
    public record Asset(String address, String symbol, @com.fasterxml.jackson.annotation.JsonProperty(required = true) int decimals) {}
    static final Asset USDG = new Asset(V3Quoter.USDG, "USDG", 6);
    static final Asset RBLX = new Asset(V3Quoter.RBLX, "RBLX", 18);

    static BigInteger input(String raw, int maxBits, int slippageBps) {
        if (slippageBps < 0 || slippageBps >= BASIS_POINTS_PER_UNIT) throw invalid(ApiErrorCode.INVALID_SLIPPAGE.value(), "Invalid slippage in basis points", "quote.slippage.invalid");
        if (raw.length() > BigInteger.ONE.shiftLeft(maxBits).toString().length() || !raw.matches("[1-9][0-9]*")) {
            throw invalid(ApiErrorCode.INVALID_AMOUNT.value(), "Expected a positive decimal amount in base units", "quote.amount.invalid");
        }
        BigInteger amount = new BigInteger(raw);
        if (amount.bitLength() > maxBits) throw invalid(ApiErrorCode.INVALID_AMOUNT.value(), "Amount exceeds protocol exact input range", "quote.amount.out_of_range");
        return amount;
    }

    static BigInteger minimumOutput(BigInteger expected, int slippageBps) {
        return expected.multiply(BigInteger.valueOf(BASIS_POINTS_PER_UNIT - slippageBps))
                .divide(BigInteger.valueOf(BASIS_POINTS_PER_UNIT));
    }

    private static ResponseStatusException invalid(String code, String detail, String diagnostic) {
        return new ApiFailure(HttpStatus.BAD_REQUEST, code, detail, diagnostic, null);
    }
}
