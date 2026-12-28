package dev.stocktokendesk.api;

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
    private static final Pattern TICKER = Pattern.compile("[A-Z][A-Z0-9.-]{0,9}");
    private static final Pattern PROTOCOL = Pattern.compile("v[34]");
    private static final Pattern ADDRESS = Pattern.compile("0x[0-9a-fA-F]{40}([0-9a-fA-F]{24})?");
    private static final Pattern DIRECTION = Pattern.compile("BUY|SELL");
    private static final Pattern TIME = Pattern.compile("[0-9T:.+Z-]{10,35}");
    private static final Pattern DECIMAL = Pattern.compile("[0-9]+(\\.[0-9]+)?");
    private static final Pattern INTEGER = Pattern.compile("[0-9]{1,78}");
    private static final List<String> QUERY = List.of("q", "direction", "amountInRaw", "slippageBps", "height", "fromBlock",
            "toBlock", "fromTime", "toTime", "lower", "upper", "blockHash", "transactionHash");
    private static final String OTHER_METHOD = "OTHER";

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
            fields.put("protocol", value("protocol", trade.protocol()));
            fields.put("pool", value("pool", trade.pool()));
            fields.put("direction", trade.direction() == null ? "[missing]" : trade.direction().name());
            fields.put("amountInRaw", value("amountInRaw", trade.amountInRaw()));
            fields.put("slippageBps", Integer.toString(trade.slippageBps()));
        }
        return fields;
    }

    private static String value(String key, String text) {
        if (text == null) return MISSING_VALUE;
        if (text.length() > MAX_LOG_VALUE_LENGTH) return REDACTED_VALUE;
        boolean safe = switch (key) {
            case "q" -> TICKER.matcher(text).matches();
            case "protocol" -> PROTOCOL.matcher(text).matches();
            case "pool", "address" -> ADDRESS.matcher(text).matches();
            case "direction" -> DIRECTION.matcher(text).matches();
            case "fromTime", "toTime" -> TIME.matcher(text).matches();
            case "lower", "upper" -> DECIMAL.matcher(text).matches();
            case "amountInRaw", "height", "chainId", "fromBlock", "toBlock", "slippageBps" -> INTEGER.matcher(text).matches();
            default -> false;
        };
        return safe ? text : REDACTED_VALUE;
    }
}
