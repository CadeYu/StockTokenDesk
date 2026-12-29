package dev.stocktokendesk.market.quote;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.EvmAddressFormat;
import java.util.regex.Pattern;

public enum UniswapProtocol {
    V3("v3", PoolIdentityLength.V3.hexDigits), V4("v4", PoolIdentityLength.V4.hexDigits);

    private final String wireName;
    private final Pattern poolIdentity;

    UniswapProtocol(String wireName, int hexDigits) {
        this.wireName = wireName;
        this.poolIdentity = Pattern.compile(EvmAddressFormat.PREFIX + "[0-9a-fA-F]{" + hexDigits + "}");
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

    private enum PoolIdentityLength {
        V3(EvmAddressFormat.ADDRESS_HEX_LENGTH),
        V4(AbiHexFormat.WORD_HEX_LENGTH);

        private final int hexDigits;

        PoolIdentityLength(int hexDigits) {
            this.hexDigits = hexDigits;
        }
    }
}
