package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.quote.QuoteFailures.RequestError;
import java.math.BigInteger;
import java.util.regex.Pattern;

public final class QuoteTerms {
    private static final int BASIS_POINTS_PER_UNIT = 10_000;
    private static final BigInteger BASIS_POINTS_PER_UNIT_VALUE = BigInteger.valueOf(BASIS_POINTS_PER_UNIT);
    private static final Pattern POSITIVE_DECIMAL = Pattern.compile("[1-9][0-9]*");
    enum PreviewKind { V3_EXACT_INPUT_PREVIEW, V4_EXACT_INPUT_PREVIEW }
    public enum Direction { BUY, SELL }
    public record Asset(String address, String symbol, @com.fasterxml.jackson.annotation.JsonProperty(required = true) int decimals) {}

    static BigInteger input(String raw, int maxBits, int slippageBps) {
        if (slippageBps < 0 || slippageBps >= BASIS_POINTS_PER_UNIT) throw RequestError.INVALID_SLIPPAGE.failure();
        if (raw.length() > BigInteger.ONE.shiftLeft(maxBits).toString().length() || !POSITIVE_DECIMAL.matcher(raw).matches()) {
            throw RequestError.INVALID_AMOUNT.failure();
        }
        BigInteger amount = new BigInteger(raw);
        if (amount.bitLength() > maxBits) throw RequestError.AMOUNT_OUT_OF_RANGE.failure();
        return amount;
    }

    static BigInteger minimumOutput(BigInteger expected, int slippageBps) {
        return expected.multiply(BASIS_POINTS_PER_UNIT_VALUE.subtract(BigInteger.valueOf(slippageBps)))
                .divide(BASIS_POINTS_PER_UNIT_VALUE);
    }

    static BigInteger minimumOutputOrThrow(BigInteger expected, int slippageBps, UniswapProtocol protocol) {
        BigInteger minimum = minimumOutput(expected, slippageBps);
        if (minimum.signum() == 0) {
            throw QuoteFailures.roundedZero(protocol);
        }
        return minimum;
    }
}
