package dev.stocktokendesk.cli;

import dev.stocktokendesk.ApplicationIdentity;
import dev.stocktokendesk.SqlStateFormat;
import java.sql.SQLException;

/** Reports command failures safely through both the JVM and Maven exec launchers. */
public final class CliDiagnostics {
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
                diagnostic += ", SQLState=" + (SqlStateFormat.isValid(state) ? state : SqlStateFormat.UNKNOWN)
                        + ", vendorCode=" + sql.getErrorCode();
            }
            String location = "";
            for (StackTraceElement frame : failure.getStackTrace()) {
                if (frame.getClassName().startsWith(ApplicationIdentity.BASE_PACKAGE_PREFIX)) {
                    location = " at " + frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber();
                    break;
                }
            }
            // Launchers render the entire cause chain, including provider messages and input values.
            throw new IllegalStateException(CliMessages.commandFailed(operation, diagnostic, location));
        }
    }
}
