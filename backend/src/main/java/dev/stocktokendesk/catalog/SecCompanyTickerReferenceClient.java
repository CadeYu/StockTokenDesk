package dev.stocktokendesk.catalog;

import java.io.IOException;
import java.util.List;

interface SecCompanyTickerReferenceClient {
    List<SecCompanyTickerReference> fetch() throws IOException;
}
