package dev.stocktokendesk.catalog;

import java.io.IOException;
import java.util.List;

interface SecMutualFundReferenceClient {
    List<SecMutualFundReference> fetch() throws IOException;
}
