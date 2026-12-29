package dev.stocktokendesk.http;

import java.net.URI;

public enum HttpScheme {
    HTTP("http"),
    HTTPS("https");

    private final String value;

    HttpScheme(String value) {
        this.value = value;
    }

    public boolean matches(URI uri) {
        return uri != null && value.equalsIgnoreCase(uri.getScheme());
    }
}
