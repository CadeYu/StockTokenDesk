package dev.stocktokendesk.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class ApiFailure extends ResponseStatusException {
    private final String code;
    private final String diagnostic;

    public ApiFailure(HttpStatus status, String code, String detail, String diagnostic, Throwable cause) {
        super(status, detail, cause);
        this.code = code;
        this.diagnostic = diagnostic;
    }

    public String code() { return code; }
    public String diagnostic() { return diagnostic; }
}
