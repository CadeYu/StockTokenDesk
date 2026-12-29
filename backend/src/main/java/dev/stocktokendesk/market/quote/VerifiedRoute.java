package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.stocktokendesk.market.PoolIdentity;
import java.util.HexFormat;
import java.util.regex.Pattern;
import org.bouncycastle.jcajce.provider.digest.Keccak;

public record VerifiedRoute(int chainId, UniswapProtocol protocol, String poolId, QuoteTerms.Asset stock,
                     QuoteTerms.Asset settlement, @JsonProperty(required = true) int feePips,
                     Integer tickSpacing, String hooks) {
    private static final int HEX_PREFIX_LENGTH = 2;
    private static final int ADDRESS_HEX_LENGTH = 40;
    private static final int ABI_WORD_HEX_LENGTH = 64;
    private static final int ABI_ADDRESS_PADDING_HEX_LENGTH = 24;
    private static final int MAX_FEE_PIPS = 1_000_000;
    private static final int V4_DYNAMIC_FEE = 0x800000;
    private static final int MIN_TICK_SPACING = 1;
    private static final int MAX_TICK_SPACING = Short.MAX_VALUE;
    private static final int MAX_TOKEN_DECIMALS = 255;
    private static final Pattern ADDRESS = Pattern.compile("0x[0-9a-f]{" + ADDRESS_HEX_LENGTH + "}");

    public VerifiedRoute {
        if (chainId != MAINNET_ID || protocol == null) {
            throw new IllegalArgumentException("Unsupported route deployment");
        }
        validateAsset(stock);
        validateAsset(settlement);
        if (stock.address().equals(settlement.address()) || feePips < 0 || (feePips > MAX_FEE_PIPS
                && !(protocol == UniswapProtocol.V4 && feePips == V4_DYNAMIC_FEE))) {
            throw new IllegalArgumentException("Invalid route pair or fee");
        }
        if (protocol == UniswapProtocol.V3) {
            if (!PoolIdentity.isV3PoolId(poolId) || feePips == MAX_FEE_PIPS || tickSpacing != null || hooks != null) {
                throw new IllegalArgumentException("Invalid v3 pool");
            }
        } else {
            if (tickSpacing == null || tickSpacing < MIN_TICK_SPACING || tickSpacing > MAX_TICK_SPACING
                    || hooks == null || !ADDRESS.matcher(hooks).matches()) {
                throw new IllegalArgumentException("Invalid v4 spacing or hooks");
            }
            String key = encodeKey(stock.address(), settlement.address(), feePips, tickSpacing, hooks);
            HexFormat hex = HexFormat.of();
            String expected = "0x" + hex.formatHex(new Keccak.Digest256().digest(hex.parseHex(key)));
            if (!expected.equals(poolId)) throw new IllegalArgumentException("PoolId does not match v4 PoolKey");
        }
    }

    private static boolean isAddress(String address) {
        return address != null && ADDRESS.matcher(address).matches() && !address.equals(V4Quoter.HOOKS);
    }

    private static void validateAsset(QuoteTerms.Asset asset) {
        if (asset == null || !isAddress(asset.address()) || asset.symbol() == null || asset.symbol().isBlank()
                || asset.decimals() < 0 || asset.decimals() > MAX_TOKEN_DECIMALS) throw new IllegalArgumentException("Invalid route asset");
    }

    String currency0() { return stock.address().compareTo(settlement.address()) < 0 ? stock.address() : settlement.address(); }
    String currency1() { return currency0().equals(stock.address()) ? settlement.address() : stock.address(); }
    public QuoteTerms.Asset input(boolean buy) { return buy ? settlement : stock; }
    public QuoteTerms.Asset output(boolean buy) { return buy ? stock : settlement; }
    public boolean zeroForOne(boolean buy) { return input(buy).address().equals(currency0()); }
    boolean quoteSupported() {
        return protocol == UniswapProtocol.V3 || (V4Quoter.HOOKS.equals(hooks) && feePips != V4_DYNAMIC_FEE);
    }

    String quoter() { return protocol == UniswapProtocol.V3 ? V3Quoter.QUOTER : V4Quoter.QUOTER; }

    public String encodedKey() { return encodeKey(currency0(), currency1(), feePips, tickSpacing, hooks); }

    private static String encodeKey(String a, String b, int fee, int spacing, String hooks) {
        boolean ordered = a.compareTo(b) < 0;
        return abiAddressWord(ordered ? a : b) + abiAddressWord(ordered ? b : a)
                + abiWord(fee) + abiWord(spacing) + abiAddressWord(hooks);
    }

    private static String abiAddressWord(String address) {
        return "0".repeat(ABI_ADDRESS_PADDING_HEX_LENGTH) + address.substring(HEX_PREFIX_LENGTH);
    }

    private static String abiWord(int value) {
        return ("%0" + ABI_WORD_HEX_LENGTH + "x").formatted(value);
    }
}
