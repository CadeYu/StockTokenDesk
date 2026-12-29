package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SecIdentifierFormatTest {
    @Test
    void recognizesSecIdentifierFormats() {
        assertTrue(SecIdentifierFormat.isCik("0000320193"));
        assertTrue(SecIdentifierFormat.isCikReference("320193"));
        assertTrue(SecIdentifierFormat.isSic("3571"));
        assertTrue(SecIdentifierFormat.isAccessionNumber("0000320193-26-000001"));
    }

    @Test
    void rejectsMalformedSecIdentifierFormats() {
        assertFalse(SecIdentifierFormat.isCik(null));
        assertFalse(SecIdentifierFormat.isCik("320193"));
        assertFalse(SecIdentifierFormat.isCikReference("0"));
        assertFalse(SecIdentifierFormat.isSic("357"));
        assertFalse(SecIdentifierFormat.isAccessionNumber("0000320193-26-1"));
    }
}
