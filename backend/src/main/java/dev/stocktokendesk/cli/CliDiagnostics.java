package dev.stocktokendesk.cli;

import java.sql.SQLException;
import java.util.regex.Pattern;

/** Reports command failures safely through both the JVM and Maven exec launchers. */
public final class CliDiagnostics {
    private static final Pattern SQL_STATE = Pattern.compile("[A-Z0-9]{5}");
    private CliDiagnostics() {}

    @FunctionalInterface
    public interface Command {
        void run() throws Exception;
    }

    public static void run(String operation, Command command) {
        try {
            command.run();
        } catch (Exception failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            String diagnostic = failure.getClass().getSimpleName();
            if (failure instanceof SQLException sql) {
                String state = sql.getSQLState();
                diagnostic += ", SQLState=" + (state != null && SQL_STATE.matcher(state).matches() ? state : "unknown")
                        + ", vendorCode=" + sql.getErrorCode();
            }
            String location = "";
            for (StackTraceElement frame : failure.getStackTrace()) {
                if (frame.getClassName().startsWith("dev.stocktokendesk.")) {
                    location = " at " + frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber();
                    break;
                }
            }
            // Launchers render the entire cause chain, including provider messages and input values.
            throw new IllegalStateException(operation + " failed (" + diagnostic + ")" + location);
        }
    }
}
