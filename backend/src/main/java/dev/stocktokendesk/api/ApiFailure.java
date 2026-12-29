package dev.stocktokendesk.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.server.ResponseStatusException;

public final class ApiFailure extends ResponseStatusException {
    private static final String REASON_PROPERTY = "reason";
    private final String code;
    private final String diagnostic;

    public ApiFailure(HttpStatus status, String code, String detail, String diagnostic, Throwable cause) {
        super(status, detail, cause);
        this.code = code;
        this.diagnostic = diagnostic;
        applyPublicProperties(getBody());
    }

    void applyPublicProperties(ProblemDetail detail) {
        if (ApiErrorCode.INSUFFICIENT_LIQUIDITY.value().equals(code)) {
            detail.setProperty(REASON_PROPERTY, code);
        }
    }

    public String code() { return code; }
    public String diagnostic() { return diagnostic; }
}
