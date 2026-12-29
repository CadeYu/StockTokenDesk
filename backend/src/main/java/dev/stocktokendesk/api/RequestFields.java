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
    private static final String OTHER_METHOD = "OTHER";
    private static final List<String> QUERY = List.of(ApiParameterNames.QUERY, ApiParameterNames.DIRECTION, ApiParameterNames.AMOUNT_IN_RAW, ApiParameterNames.SLIPPAGE_BPS, ApiParameterNames.HEIGHT, ApiParameterNames.FROM_BLOCK,
            ApiParameterNames.TO_BLOCK, ApiParameterNames.FROM_TIME, ApiParameterNames.TO_TIME, ApiParameterNames.LOWER, ApiParameterNames.UPPER, ApiParameterNames.BLOCK_HASH, ApiParameterNames.TRANSACTION_HASH);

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
            fields.put(ApiParameterNames.PROTOCOL, value(ApiParameterNames.PROTOCOL, trade.protocol()));
            fields.put(ApiParameterNames.POOL, value(ApiParameterNames.POOL, trade.pool()));
            fields.put(ApiParameterNames.DIRECTION, trade.direction() == null ? MISSING_VALUE : trade.direction().name());
            fields.put(ApiParameterNames.AMOUNT_IN_RAW, value(ApiParameterNames.AMOUNT_IN_RAW, trade.amountInRaw()));
            fields.put(ApiParameterNames.SLIPPAGE_BPS, Integer.toString(trade.slippageBps()));
        }
        return fields;
    }

    private static String value(String key, String text) {
        if (text == null) return MISSING_VALUE;
        if (text.length() > MAX_LOG_VALUE_LENGTH) return REDACTED_VALUE;
        boolean safe = switch (key) {
            case ApiParameterNames.QUERY -> TICKER.matcher(text).matches();
            case ApiParameterNames.PROTOCOL -> UniswapProtocol.isWireName(text);
            case ApiParameterNames.POOL, ApiParameterNames.ADDRESS -> ADDRESS.matcher(text).matches();
            case ApiParameterNames.DIRECTION -> DIRECTION.matcher(text).matches();
            case ApiParameterNames.FROM_TIME, ApiParameterNames.TO_TIME -> TIME.matcher(text).matches();
            case ApiParameterNames.LOWER, ApiParameterNames.UPPER -> DECIMAL.matcher(text).matches();
            case ApiParameterNames.AMOUNT_IN_RAW, ApiParameterNames.HEIGHT, ApiParameterNames.CHAIN_ID, ApiParameterNames.FROM_BLOCK, ApiParameterNames.TO_BLOCK, ApiParameterNames.SLIPPAGE_BPS -> INTEGER.matcher(text).matches();
            default -> false;
        };
        return safe ? text : REDACTED_VALUE;
    }
}
