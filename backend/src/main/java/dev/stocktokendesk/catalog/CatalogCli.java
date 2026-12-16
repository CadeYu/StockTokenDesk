package dev.stocktokendesk.catalog;

import dev.stocktokendesk.cli.CliDiagnostics;
import dev.stocktokendesk.storage.MapperSessions;
import dev.stocktokendesk.storage.ProjectDatabase;

import java.nio.file.Path;
import java.util.Optional;
import org.flywaydb.core.Flyway;

public final class CatalogCli {
    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("import")) {
            CliDiagnostics.run("catalog import", () -> {
                RhjSnapshot snapshot = RhjSnapshot.read(Path.of(args[1]));
                long version = service().publish(snapshot);
                System.out.printf("Snapshot %d: %s, %d tokens%n", version, snapshot.observedDate(), snapshot.tokens().size());
            });
        } else if (args.length == 1 && args[0].equals("latest")) {
            CliDiagnostics.run("catalog latest", () -> {
                Optional<RhjSnapshot> latest = service().latest();
                System.out.println(latest.map(s -> "Latest snapshot: " + s.observedDate() + ", " + s.tokens().size() + " tokens")
                        .orElse("No published snapshot"));
            });
        } else if (args.length == 1 && args[0].equals("migrate")) {
            CliDiagnostics.run("catalog migrate", () -> Flyway.configure().dataSource(ProjectDatabase.fromEnvironment()).load().migrate());
        } else {
            throw new IllegalArgumentException("Usage: CatalogCli migrate | import <reconciliation.json> | latest");
        }
    }

    private static CatalogService service() {
        return new CatalogService(new CatalogDao(MapperSessions.factory(ProjectDatabase.fromEnvironment())));
    }
}
