package dev.stocktokendesk.api;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

final class RequestFields {
    static final String BODY = RequestFields.class.getName() + ".body";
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
                || pattern == null) return "/api/[unmatched]";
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
        if (text == null) return "[missing]";
        if (text.length() > 80) return "[redacted]";
        boolean safe = switch (key) {
            case "q" -> text.matches("[A-Z][A-Z0-9.-]{0,9}");
            case "protocol" -> text.matches("v[34]");
            case "pool", "address" -> text.matches("0x[0-9a-fA-F]{40}([0-9a-fA-F]{24})?");
            case "direction" -> text.matches("BUY|SELL");
            case "fromTime", "toTime" -> text.matches("[0-9T:.+Z-]{10,35}");
            case "lower", "upper" -> text.matches("[0-9]+(\\.[0-9]+)?");
            case "amountInRaw", "height", "chainId", "fromBlock", "toBlock", "slippageBps" -> text.matches("[0-9]{1,78}");
            default -> false;
        };
        return safe ? text : "[redacted]";
    }
}
