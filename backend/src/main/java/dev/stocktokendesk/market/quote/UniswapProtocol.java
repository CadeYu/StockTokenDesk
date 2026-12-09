package dev.stocktokendesk.market.quote;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.regex.Pattern;

public enum UniswapProtocol {
    V3("v3", 40), V4("v4", 64);

    private final String wireName;
    private final Pattern poolIdentity;

    UniswapProtocol(String wireName, int hexDigits) {
        this.wireName = wireName;
        this.poolIdentity = Pattern.compile("0x[0-9a-fA-F]{" + hexDigits + "}");
    }

    @JsonValue
    public String wireName() {
        return wireName;
    }

    boolean accepts(String pool) {
        return pool != null && poolIdentity.matcher(pool).matches();
    }

    @JsonCreator
    static UniswapProtocol parse(String name) {
        for (UniswapProtocol protocol : values()) {
            if (protocol.wireName.equals(name)) return protocol;
        }
        throw new IllegalArgumentException("Unsupported protocol");
    }
}
