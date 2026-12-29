package dev.stocktokendesk.cli;

final class CliMessages {
    static String commandFailed(String operation, String diagnostic, String location) {
        return operation + " failed (" + diagnostic + ")" + location;
    }

    private CliMessages() {
    }
}
