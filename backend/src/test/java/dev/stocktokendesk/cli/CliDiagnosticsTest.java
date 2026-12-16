package dev.stocktokendesk.cli;

import dev.stocktokendesk.catalog.CatalogCli;
import dev.stocktokendesk.catalog.RhjSnapshot;
import dev.stocktokendesk.market.poolindex.PoolIndexCli;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class CliDiagnosticsTest {
    @TempDir Path directory;

    @Test void launcherReportsSafeFailuresAndKeepsStdoutEmpty() throws Exception {
        String marker = "private-test-credential";
        String missing = directory.resolve(marker).toString();
        assertFailure(RhjSnapshot.class, List.of(missing), "snapshot read failed", marker);
        assertFailure(CatalogCli.class, List.of("import", missing), "catalog import failed", marker);
        assertFailure(PoolIndexCli.class, List.of("report", marker, "20"), "pool report failed (NumberFormatException)", marker);
    }

    private void assertFailure(Class<?> entry, List<String> args, String diagnostic, String marker) throws Exception {
        Path stdout = directory.resolve("stdout");
        Path stderr = directory.resolve("stderr");
        ProcessBuilder launcher = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), entry.getName());
        launcher.command().addAll(args);
        Process process = launcher.redirectOutput(stdout.toFile()).redirectError(stderr.toFile()).start();
        assertEquals(1, process.waitFor());
        assertEquals("", Files.readString(stdout));
        String error = Files.readString(stderr);
        assertTrue(error.contains(diagnostic), error);
        assertFalse(error.contains(marker));
    }
}
