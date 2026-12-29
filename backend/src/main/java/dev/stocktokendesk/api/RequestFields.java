package dev.stocktokendesk.api;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.HttpMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

final class RequestFields {
    static final String BODY = RequestFields.class.getName() + ".body";
    private static final String UNMATCHED_PATH = "/api/[unmatched]";
    private static final String MISSING_VALUE = "[missing]";
    private static final String REDACTED_VALUE = "[redacted]";
    private static final int MAX_LOG_VALUE_LENGTH = 80;
    private static final int TICKER_MAX_SUFFIX_LENGTH = 9;
    private static final int TIME_MIN_LENGTH = 10;
    private static final int TIME_MAX_LENGTH = 35;
    private static final Pattern TICKER = Pattern.compile("[A-Z][A-Z0-9.-]{0," + TICKER_MAX_SUFFIX_LENGTH + "}");
    private static final Pattern ADDRESS = Pattern.compile(EvmAddressFormat.PREFIX + "[0-9a-fA-F]{"
            + EvmAddressFormat.ADDRESS_HEX_LENGTH + "}([0-9a-fA-F]{" + AbiHexFormat.ADDRESS_PADDING_HEX_LENGTH + "})?");
    private static final Pattern DIRECTION = Pattern.compile("BUY|SELL");
    private static final Pattern TIME = Pattern.compile("[0-9T:.+Z-]{" + TIME_MIN_LENGTH + "," + TIME_MAX_LENGTH + "}");
    private static final Pattern DECIMAL = Pattern.compile("[0-9]+(\\.[0-9]+)?");
    private static final Pattern INTEGER = Pattern.compile("[0-9]{1," + AbiIntegerLimits.UINT256_MAX_DECIMAL_DIGITS + "}");
    private static final String Q_FIELD = "q";
    private static final String ADDRESS_FIELD = "address";
    private static final String CHAIN_ID_FIELD = "chainId";
    private static final String PROTOCOL_FIELD = "protocol";
    private static final String POOL_FIELD = "pool";
    private static final String DIRECTION_FIELD = "direction";
    private static final String AMOUNT_IN_RAW_FIELD = "amountInRaw";
    private static final String SLIPPAGE_BPS_FIELD = "slippageBps";
    private static final String HEIGHT_FIELD = "height";
    private static final String FROM_BLOCK_FIELD = "fromBlock";
    private static final String TO_BLOCK_FIELD = "toBlock";
    private static final String FROM_TIME_FIELD = "fromTime";
    private static final String TO_TIME_FIELD = "toTime";
    private static final String LOWER_FIELD = "lower";
    private static final String UPPER_FIELD = "upper";
    private static final String BLOCK_HASH_FIELD = "blockHash";
    private static final String TRANSACTION_HASH_FIELD = "transactionHash";
    private static final String OTHER_METHOD = "OTHER";
    private static final List<String> QUERY = List.of(Q_FIELD, DIRECTION_FIELD, AMOUNT_IN_RAW_FIELD, SLIPPAGE_BPS_FIELD, HEIGHT_FIELD, FROM_BLOCK_FIELD,
            TO_BLOCK_FIELD, FROM_TIME_FIELD, TO_TIME_FIELD, LOWER_FIELD, UPPER_FIELD, BLOCK_HASH_FIELD, TRANSACTION_HASH_FIELD);

    private RequestFields() {}

    static String method(HttpServletRequest request) {
        try {
            return HttpMethod.valueOf(request.getMethod()).name();
        } catch (IllegalArgumentException invalid) {
            return OTHER_METHOD;
        }
    }

    static String path(HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (!(request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) instanceof HandlerMethod)
                || pattern == null) return UNMATCHED_PATH;
        String route = pattern.toString();
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (variables instanceof Map<?, ?> values) {
            for (Map.Entry<?, ?> entry : values.entrySet()) {
                String name = entry.getKey().toString();
                route = route.replace("{" + name + "}", value(name, String.valueOf(entry.getValue())));
            }
        }
        return request.getContextPath() + route;
    }

    static Map<String, String> parameters(HttpServletRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (HttpMethod.GET.matches(request.getMethod())) {
            for (String key : QUERY) {
                String input = request.getParameter(key);
                if (input != null) fields.put(key, value(key, input));
            }
        }
        if (request.getAttribute(BODY) instanceof TradeLogFields trade) {
            fields.put(PROTOCOL_FIELD, value(PROTOCOL_FIELD, trade.protocol()));
            fields.put(POOL_FIELD, value(POOL_FIELD, trade.pool()));
            fields.put(DIRECTION_FIELD, trade.direction() == null ? MISSING_VALUE : trade.direction().name());
            fields.put(AMOUNT_IN_RAW_FIELD, value(AMOUNT_IN_RAW_FIELD, trade.amountInRaw()));
            fields.put(SLIPPAGE_BPS_FIELD, Integer.toString(trade.slippageBps()));
        }
        return fields;
    }

    private static String value(String key, String text) {
        if (text == null) return MISSING_VALUE;
        if (text.length() > MAX_LOG_VALUE_LENGTH) return REDACTED_VALUE;
        boolean safe = switch (key) {
            case Q_FIELD -> TICKER.matcher(text).matches();
            case PROTOCOL_FIELD -> UniswapProtocol.isWireName(text);
            case POOL_FIELD, ADDRESS_FIELD -> ADDRESS.matcher(text).matches();
            case DIRECTION_FIELD -> DIRECTION.matcher(text).matches();
            case FROM_TIME_FIELD, TO_TIME_FIELD -> TIME.matcher(text).matches();
            case LOWER_FIELD, UPPER_FIELD -> DECIMAL.matcher(text).matches();
            case AMOUNT_IN_RAW_FIELD, HEIGHT_FIELD, CHAIN_ID_FIELD, FROM_BLOCK_FIELD, TO_BLOCK_FIELD, SLIPPAGE_BPS_FIELD -> INTEGER.matcher(text).matches();
            default -> false;
        };
        return safe ? text : REDACTED_VALUE;
    }
}
