package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Locale;

final class SecIdentifierFormat {
    private static final int CIK_WIDTH = 10;
    private static final long MAX_CIK = 9_999_999_999L;

    private SecIdentifierFormat() {
    }

    static String normalizeCik(JsonNode value) {
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong()) {
            return null;
        }
        long number = value.longValue();
        if (number < 0 || number > MAX_CIK) {
            return null;
        }
        return String.format(Locale.ROOT, "%0" + CIK_WIDTH + "d", number);
    }
}
