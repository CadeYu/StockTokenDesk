package dev.stocktokendesk.http;

final class ProviderHttpMessages {
    private static final String HTTP_STATUS_PREFIX = "Provider HTTP status ";
    static final String EMPTY_RESPONSE = "Empty provider response";
    static final String INTERRUPTED = "Provider request interrupted";
    static final String TIMEOUT = "Provider request timed out";
    static final String RESPONSE_TOO_LARGE = "Provider response exceeds size limit";
    static final String TRANSPORT = "Provider transport failure";

    private ProviderHttpMessages() {
    }

    static String httpStatus(int status) {
        return HTTP_STATUS_PREFIX + status;
    }
}
