package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Locale;
import java.util.regex.Pattern;

final class SecIdentifierFormat {
    private static final int CIK_WIDTH = 10;
    private static final long MAX_CIK = 9_999_999_999L;
    private static final Pattern CIK = Pattern.compile("[0-9]{10}");
    private static final Pattern SIC = Pattern.compile("[0-9]{4}");
    private static final Pattern ACCESSION_NUMBER = Pattern.compile("[0-9]{10}-[0-9]{2}-[0-9]{6}");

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

    static boolean isCik(String value) {
        return value != null && CIK.matcher(value).matches();
    }

    static boolean isSic(String value) {
        return value != null && SIC.matcher(value).matches();
    }

    static boolean isAccessionNumber(String value) {
        return value != null && ACCESSION_NUMBER.matcher(value).matches();
    }
}
