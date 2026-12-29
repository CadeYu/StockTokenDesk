package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import java.math.BigInteger;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class QuoteTerms {
    private static final int BASIS_POINTS_PER_UNIT = 10_000;
    private static final BigInteger BASIS_POINTS_PER_UNIT_VALUE = BigInteger.valueOf(BASIS_POINTS_PER_UNIT);
    private static final Pattern POSITIVE_DECIMAL = Pattern.compile("[1-9][0-9]*");
    enum PreviewKind { V3_EXACT_INPUT_PREVIEW, V4_EXACT_INPUT_PREVIEW }
    public enum Direction { BUY, SELL }
    public record Asset(String address, String symbol, @com.fasterxml.jackson.annotation.JsonProperty(required = true) int decimals) {}

    static BigInteger input(String raw, int maxBits, int slippageBps) {
        if (slippageBps < 0 || slippageBps >= BASIS_POINTS_PER_UNIT) throw invalid(ApiErrorCode.INVALID_SLIPPAGE.value(), QuoteMessages.INVALID_SLIPPAGE, QuoteDiagnostics.INVALID_SLIPPAGE);
        if (raw.length() > BigInteger.ONE.shiftLeft(maxBits).toString().length() || !POSITIVE_DECIMAL.matcher(raw).matches()) {
            throw invalid(ApiErrorCode.INVALID_AMOUNT.value(), QuoteMessages.INVALID_AMOUNT, QuoteDiagnostics.INVALID_AMOUNT);
        }
        BigInteger amount = new BigInteger(raw);
        if (amount.bitLength() > maxBits) throw invalid(ApiErrorCode.INVALID_AMOUNT.value(), QuoteMessages.AMOUNT_OUT_OF_RANGE, QuoteDiagnostics.AMOUNT_OUT_OF_RANGE);
        return amount;
    }

    static BigInteger minimumOutput(BigInteger expected, int slippageBps) {
        return expected.multiply(BASIS_POINTS_PER_UNIT_VALUE.subtract(BigInteger.valueOf(slippageBps)))
                .divide(BASIS_POINTS_PER_UNIT_VALUE);
    }

    static BigInteger minimumOutputOrThrow(BigInteger expected, int slippageBps, String protocol) {
        BigInteger minimum = minimumOutput(expected, slippageBps);
        if (minimum.signum() == 0) {
            throw new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY,
                    ApiErrorCode.MINIMUM_OUTPUT_ROUNDS_TO_ZERO.value(),
                    QuoteMessages.MINIMUM_OUTPUT_ROUNDED_ZERO, protocol + ".minimum_output.rounded_zero", null);
        }
        return minimum;
    }

    private static ResponseStatusException invalid(String code, String detail, String diagnostic) {
        return new ApiFailure(HttpStatus.BAD_REQUEST, code, detail, diagnostic, null);
    }
}
