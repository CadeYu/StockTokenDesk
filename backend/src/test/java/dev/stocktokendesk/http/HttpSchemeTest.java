package dev.stocktokendesk.http;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import org.junit.jupiter.api.Test;

class HttpSchemeTest {
    @Test
    void matchesSchemesWithoutAllowingAUrlToChangeTheClosedSet() {
        assertTrue(HttpScheme.HTTP.matches(URI.create("http://localhost")));
        assertTrue(HttpScheme.HTTPS.matches(URI.create("HTTPS://example.com")));
        assertFalse(HttpScheme.HTTP.matches(URI.create("ftp://example.com")));
        assertFalse(HttpScheme.HTTPS.matches(null));
    }
}
