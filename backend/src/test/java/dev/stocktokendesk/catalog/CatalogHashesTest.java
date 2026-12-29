package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;

class CatalogHashesTest {
    @Test
    void preservesPublishedFingerprintAcrossInputOrderAndMultibyteNames() {
        LocalDate date = LocalDate.of(2026, 12, 1);
        RhjSnapshot.Token a = new RhjSnapshot.Token(4663, "0x" + "1".repeat(40), "uid-a", "A", "A · Stock");
        RhjSnapshot.Token b = new RhjSnapshot.Token(1, "0x" + "2".repeat(40), "uid-b", "B", "B Stock");
        byte[] fingerprint = CatalogHashes.fingerprint(new RhjSnapshot(date, List.of(a, b)));
        assertEquals("63808d0a6b81d54043c6d86c353fffe0aff93b397d297469fbc827981fcb797d",
                HexFormat.of().formatHex(fingerprint));
        assertArrayEquals(fingerprint, CatalogHashes.fingerprint(new RhjSnapshot(date, List.of(b, a))));
    }
}
