package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SecIdentifierFormat {
    private static final int CIK_WIDTH = 10;
    private static final int SIC_WIDTH = 4;
    private static final int ACCESSION_YEAR_WIDTH = 2;
    private static final int ACCESSION_SEQUENCE_WIDTH = 6;
    private static final long MAX_CIK = 9_999_999_999L;
    private static final Pattern CIK = Pattern.compile("[0-9]{" + CIK_WIDTH + "}");
    private static final Pattern CIK_REFERENCE = Pattern.compile("[1-9][0-9]{0," + (CIK_WIDTH - 1) + "}");
    private static final Pattern SIC = Pattern.compile("[0-9]{" + SIC_WIDTH + "}");
    private static final Pattern ACCESSION_NUMBER = Pattern.compile("[0-9]{" + CIK_WIDTH + "}-[0-9]{"
            + ACCESSION_YEAR_WIDTH + "}-[0-9]{" + ACCESSION_SEQUENCE_WIDTH + "}");

    private SecIdentifierFormat() {
    }

    public static String normalizeCik(JsonNode value) {
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong()) {
            return null;
        }
        long number = value.longValue();
        if (number < 0 || number > MAX_CIK) {
            return null;
        }
        return String.format(Locale.ROOT, "%0" + CIK_WIDTH + "d", number);
    }

    public static boolean isCik(String value) {
        return value != null && CIK.matcher(value).matches();
    }

    public static boolean isCikReference(String value) {
        return value != null && CIK_REFERENCE.matcher(value).matches();
    }

    public static boolean isSic(String value) {
        return value != null && SIC.matcher(value).matches();
    }

    public static boolean isAccessionNumber(String value) {
        return value != null && ACCESSION_NUMBER.matcher(value).matches();
    }
}
