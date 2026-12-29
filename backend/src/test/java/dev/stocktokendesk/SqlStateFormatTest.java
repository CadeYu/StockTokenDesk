package dev.stocktokendesk;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SqlStateFormatTest {
    @Test
    void acceptsOnlyFiveUppercaseAlphaNumericCharacters() {
        assertTrue(SqlStateFormat.isValid("23000"));
        assertTrue(SqlStateFormat.isValid("HY000"));
        assertFalse(SqlStateFormat.isValid("hy000"));
        assertFalse(SqlStateFormat.isValid("2300"));
        assertFalse(SqlStateFormat.isValid(null));
    }
}
