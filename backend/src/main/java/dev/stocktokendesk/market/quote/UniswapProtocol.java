package dev.stocktokendesk.market.quote;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.market.PoolIdentity;
import java.math.BigInteger;

public enum UniswapProtocol {
    V3("v3", AbiIntegerLimits.INT256_POSITIVE_BITS, "0x33e885ed0ec9bf04ecfb19341582aadcb4c8a9e7",
            "0xcaf681a66d020601342297493863e78c959e5cb2",
            "0x1f7d7550b1b028f7571e69a784071f0205fd2efa", null, null),
    V4("v4", AbiIntegerLimits.UINT128_BITS, "0x8dc178efb8111bb0973dd9d722ebeff267c98f94",
            "0x204faca1764b154221e35c0d20abb3c525710498", null,
            "0x8366a39cc670b4001a1121b8f6a443a643e40951",
            "0x0000000000000000000000000000000000000000");

    public static final String PERMIT2_ADDRESS = "0x000000000022d473030f116ddee9f6b43ac78ba3";

    private final String wireName;
    private final int exactInputBits;
    private final int exactInputDigits;
    private final String quoterAddress;
    private final String routerAddress;
    private final String factoryAddress;
    private final String poolManagerAddress;
    private final String defaultHooks;

    UniswapProtocol(String wireName, int exactInputBits, String quoterAddress, String routerAddress, String factoryAddress,
            String poolManagerAddress, String defaultHooks) {
        this.wireName = wireName;
        this.exactInputBits = exactInputBits;
        this.exactInputDigits = BigInteger.ONE.shiftLeft(exactInputBits).subtract(BigInteger.ONE).toString().length();
        this.quoterAddress = quoterAddress;
        this.routerAddress = routerAddress;
        this.factoryAddress = factoryAddress;
        this.poolManagerAddress = poolManagerAddress;
        this.defaultHooks = defaultHooks;
    }

    @JsonValue
    public String wireName() {
        return wireName;
    }

    public String quoterAddress() {
        return quoterAddress;
    }

    public String routerAddress() {
        return routerAddress;
    }

    public String factoryAddress() {
        if (factoryAddress == null) throw new IllegalStateException(QuoteMessages.factoryNotConfigured(wireName));
        return factoryAddress;
    }

    public String poolManagerAddress() {
        if (poolManagerAddress == null) throw new IllegalStateException(QuoteMessages.poolManagerNotConfigured(wireName));
        return poolManagerAddress;
    }

    public String defaultHooks() {
        if (defaultHooks == null) throw new IllegalStateException(QuoteMessages.defaultHooksNotConfigured(wireName));
        return defaultHooks;
    }

    public static boolean isWireName(String value) {
        for (UniswapProtocol protocol : values()) {
            if (protocol.wireName.equals(value)) return true;
        }
        return false;
    }

    int exactInputDigits() {
        return exactInputDigits;
    }

    boolean acceptsExactInput(BigInteger amount) {
        return amount != null && amount.signum() > 0 && amount.bitLength() <= exactInputBits;
    }

    boolean accepts(String pool) {
        return this == V3 ? PoolIdentity.isV3PoolId(pool) : PoolIdentity.isV4PoolId(pool);
    }

    @JsonCreator
    static UniswapProtocol parse(String name) {
        for (UniswapProtocol protocol : values()) {
            if (protocol.wireName.equals(name)) return protocol;
        }
        throw new IllegalArgumentException(QuoteMessages.UNSUPPORTED_PROTOCOL);
    }
}
