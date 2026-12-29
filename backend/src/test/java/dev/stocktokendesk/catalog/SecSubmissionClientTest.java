package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.catalog.SecSubmissionClient.Listing;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SecSubmissionClientTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void separatesIssuersAndPreservesAmbiguousExchanges() throws IOException {
        String directory = """
                {"fields":["cik","name","ticker","exchange"],"data":[
                    [1,"First","ABC","NYSE"], [1,"First","ABC","Nasdaq"],
                    [2,"Second","ABC","Nasdaq"], [2,"Second","ABC","Nasdaq"],
                    [3,"Missing exchange","DEF"], [null,"Unknown","GHI","NYSE"]
                ]}
                """;
        assertEquals(Map.of(new Listing("0000000001", "ABC"), "", new Listing("0000000002", "ABC"), "Nasdaq"),
                SecSubmissionClient.parseExchanges(json.readTree(directory)));
    }

    @Test
    void rejectsReorderedColumnsBeforeInterpretingAnyRow() {
        assertThrows(IOException.class, () -> SecSubmissionClient.parseExchanges(json.readTree("""
                {"fields":["cik","name","exchange","ticker"],"data":[]}
                """)));
    }
}
