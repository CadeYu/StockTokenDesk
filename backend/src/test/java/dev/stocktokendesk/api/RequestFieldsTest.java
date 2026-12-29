package dev.stocktokendesk.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RequestFieldsTest {
    private static final String REDACTED_VALUE = "[redacted]";

    @Test
    void keepsRequestLogFormatBoundariesStable() {
        Map<String, String> parameters = new HashMap<>();
        parameters.put("q", "ABCDEFGHIJ");
        parameters.put("fromTime", "2026-12-29");
        parameters.put("amountInRaw", "123456789012345678901234567890123456789012345678901234567890123456789012345678");

        Map<String, String> fields = RequestFields.parameters(request(parameters));

        assertEquals("ABCDEFGHIJ", fields.get("q"));
        assertEquals("2026-12-29", fields.get("fromTime"));
        assertEquals(parameters.get("amountInRaw"), fields.get("amountInRaw"));
    }

    @Test
    void redactsValuesThatExceedNamedFormatBoundaries() {
        Map<String, String> parameters = new HashMap<>();
        parameters.put("q", "ABCDEFGHIJK");
        parameters.put("fromTime", "2026-12-29T00:00:00.000+00:00Zx");
        parameters.put("amountInRaw", "1234567890123456789012345678901234567890123456789012345678901234567890123456789");

        Map<String, String> fields = RequestFields.parameters(request(parameters));

        assertEquals(REDACTED_VALUE, fields.get("q"));
        assertEquals(REDACTED_VALUE, fields.get("fromTime"));
        assertEquals(REDACTED_VALUE, fields.get("amountInRaw"));
    }

    @Test
    void acceptsOnlyProtocolNamesOwnedByTheProtocolEnum() {
        Map<String, String> parameters = new HashMap<>();
        Map<String, String> fields = RequestFields.parameters(request(parameters,
                new TradeFields("v4", "0x" + "1".repeat(40), null, "1", 0)));
        assertEquals("v4", fields.get("protocol"));

        fields = RequestFields.parameters(request(parameters,
                new TradeFields("v5", "0x" + "1".repeat(40), null, "1", 0)));
        assertEquals(REDACTED_VALUE, fields.get("protocol"));
    }

    private static HttpServletRequest request(Map<String, String> parameters) {
        return request(parameters, null);
    }

    private static HttpServletRequest request(Map<String, String> parameters, TradeLogFields body) {
        InvocationHandler handler = new RequestHandler(parameters, body);
        return (HttpServletRequest) Proxy.newProxyInstance(
                RequestFieldsTest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                handler);
    }

    private record TradeFields(String protocol, String pool, Enum<?> direction, String amountInRaw,
                               int slippageBps) implements TradeLogFields {}

    private static final class RequestHandler implements InvocationHandler {
        private final Map<String, String> parameters;
        private final TradeLogFields body;

        private RequestHandler(Map<String, String> parameters, TradeLogFields body) {
            this.parameters = parameters;
            this.body = body;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) {
            if ("getMethod".equals(method.getName())) return "GET";
            if ("getParameter".equals(method.getName())) return parameters.get(arguments[0]);
            if ("getAttribute".equals(method.getName())) return RequestFields.BODY.equals(arguments[0]) ? body : null;
            return defaultValue(method.getReturnType());
        }

        private static Object defaultValue(Class<?> type) {
            if (!type.isPrimitive()) return null;
            if (type == boolean.class) return false;
            if (type == byte.class) return (byte) 0;
            if (type == short.class) return (short) 0;
            if (type == int.class) return 0;
            if (type == long.class) return 0L;
            if (type == float.class) return 0F;
            if (type == double.class) return 0D;
            if (type == char.class) return '\0';
            return null;
        }
    }
}
