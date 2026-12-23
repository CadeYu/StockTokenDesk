package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.HexFormat;
import java.util.regex.Pattern;
import org.bouncycastle.jcajce.provider.digest.Keccak;

public record VerifiedRoute(int chainId, UniswapProtocol protocol, String poolId, QuoteTerms.Asset stock,
                     QuoteTerms.Asset settlement, @JsonProperty(required = true) int feePips,
                     Integer tickSpacing, String hooks) {
    private static final Pattern ADDRESS = Pattern.compile("0x[0-9a-f]{40}");
    private static final int FEE_PIPS_PER_UNIT = 1_000_000;
    private static final int V4_DYNAMIC_FEE = 0x800000;
    private static final int MAX_TOKEN_DECIMALS = 255;

    public VerifiedRoute {
        if (chainId != MAINNET_ID || protocol == null) {
            throw new IllegalArgumentException("Unsupported route deployment");
        }
        validateAsset(stock);
        validateAsset(settlement);
        if (stock.address().equals(settlement.address()) || feePips < 0 || (feePips > FEE_PIPS_PER_UNIT
                && !(protocol == UniswapProtocol.V4 && feePips == V4_DYNAMIC_FEE))) {
            throw new IllegalArgumentException("Invalid route pair or fee");
        }
        if (protocol == UniswapProtocol.V3) {
            if (!isAddress(poolId) || feePips == FEE_PIPS_PER_UNIT || tickSpacing != null || hooks != null) {
                throw new IllegalArgumentException("Invalid v3 pool");
            }
        } else {
            if (tickSpacing == null || tickSpacing < 1 || tickSpacing > Short.MAX_VALUE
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
        return "%024x%s%024x%s%064x%064x%024x%s".formatted(0, (ordered ? a : b).substring(2),
                0, (ordered ? b : a).substring(2), fee, spacing, 0, hooks.substring(2));
    }
}
