package dev.stocktokendesk.market.quote;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.stocktokendesk.market.PoolIdentity;

public enum UniswapProtocol {
    V3("v3"), V4("v4");

    private final String wireName;

    UniswapProtocol(String wireName) {
        this.wireName = wireName;
    }

    @JsonValue
    public String wireName() {
        return wireName;
    }

    public static boolean isWireName(String value) {
        for (UniswapProtocol protocol : values()) {
            if (protocol.wireName.equals(value)) return true;
        }
        return false;
    }

    boolean accepts(String pool) {
        return this == V3 ? PoolIdentity.isV3PoolId(pool) : PoolIdentity.isV4PoolId(pool);
    }

    @JsonCreator
    static UniswapProtocol parse(String name) {
        for (UniswapProtocol protocol : values()) {
            if (protocol.wireName.equals(name)) return protocol;
        }
        throw new IllegalArgumentException("Unsupported protocol");
    }
}
