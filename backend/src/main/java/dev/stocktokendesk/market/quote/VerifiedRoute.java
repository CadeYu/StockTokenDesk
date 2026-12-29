package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.stocktokendesk.chain.AbiArgument;
import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.market.PoolIdentity;
import java.util.HexFormat;
import org.bouncycastle.jcajce.provider.digest.Keccak;

public record VerifiedRoute(int chainId, UniswapProtocol protocol, String poolId, QuoteTerms.Asset stock,
                     QuoteTerms.Asset settlement, @JsonProperty(required = true) int feePips,
                     Integer tickSpacing, String hooks) {
    private static final int MAX_FEE_PIPS = 1_000_000;
    private static final int V4_DYNAMIC_FEE = 0x800000;
    private static final int MIN_TICK_SPACING = 1;
    private static final int MAX_TICK_SPACING = Short.MAX_VALUE;
    private static final int MAX_TOKEN_DECIMALS = AbiIntegerLimits.UINT8_MAX_VALUE;

    public VerifiedRoute {
        if (chainId != MAINNET_ID || protocol == null) {
            throw new IllegalArgumentException(VerifiedRouteMessages.UNSUPPORTED_ROUTE_DEPLOYMENT);
        }
        validateAsset(stock);
        validateAsset(settlement);
        if (stock.address().equals(settlement.address()) || feePips < 0 || (feePips > MAX_FEE_PIPS
                && !(protocol == UniswapProtocol.V4 && feePips == V4_DYNAMIC_FEE))) {
            throw new IllegalArgumentException(VerifiedRouteMessages.INVALID_ROUTE_PAIR_OR_FEE);
        }
        if (protocol == UniswapProtocol.V3) {
            if (!PoolIdentity.isV3PoolId(poolId) || feePips == MAX_FEE_PIPS || tickSpacing != null || hooks != null) {
                throw new IllegalArgumentException(VerifiedRouteMessages.INVALID_V3_POOL);
            }
        } else {
            if (tickSpacing == null || tickSpacing < MIN_TICK_SPACING || tickSpacing > MAX_TICK_SPACING
                    || hooks == null || !EvmAddressFormat.isLowercaseAddress(hooks)) {
                throw new IllegalArgumentException(VerifiedRouteMessages.INVALID_V4_SPACING_OR_HOOKS);
            }
            String key = encodeKey(stock.address(), settlement.address(), feePips, tickSpacing, hooks);
            HexFormat hex = HexFormat.of();
            String expected = EvmAddressFormat.PREFIX + hex.formatHex(new Keccak.Digest256().digest(hex.parseHex(key)));
            if (!expected.equals(poolId)) throw new IllegalArgumentException(VerifiedRouteMessages.POOL_ID_MISMATCH);
        }
    }

    private static boolean isAddress(String address) {
        return EvmAddressFormat.isLowercaseAddress(address) && !address.equals(UniswapProtocol.V4.defaultHooks());
    }

    private static void validateAsset(QuoteTerms.Asset asset) {
        if (asset == null || !isAddress(asset.address()) || asset.symbol() == null || asset.symbol().isBlank()
                || asset.decimals() < 0 || asset.decimals() > MAX_TOKEN_DECIMALS) {
            throw new IllegalArgumentException(VerifiedRouteMessages.INVALID_ROUTE_ASSET);
        }
    }

    String currency0() { return stock.address().compareTo(settlement.address()) < 0 ? stock.address() : settlement.address(); }
    String currency1() { return currency0().equals(stock.address()) ? settlement.address() : stock.address(); }
    public QuoteTerms.Asset input(boolean buy) { return buy ? settlement : stock; }
    public QuoteTerms.Asset output(boolean buy) { return buy ? stock : settlement; }
    public boolean zeroForOne(boolean buy) { return input(buy).address().equals(currency0()); }
    public boolean settlementTokenIsToken0() { return settlement.address().compareTo(stock.address()) < 0; }
    boolean quoteSupported() {
        return protocol == UniswapProtocol.V3 || (UniswapProtocol.V4.defaultHooks().equals(hooks) && feePips != V4_DYNAMIC_FEE);
    }

    String quoter() { return protocol.quoterAddress(); }

    public String encodedKey() { return encodeKey(currency0(), currency1(), feePips, tickSpacing, hooks); }

    private static String encodeKey(String a, String b, int fee, int spacing, String hooks) {
        boolean ordered = a.compareTo(b) < 0;
        return AbiArgument.tuple(AbiArgument.address(ordered ? a : b), AbiArgument.address(ordered ? b : a),
                AbiArgument.word(fee), AbiArgument.word(spacing), AbiArgument.address(hooks));
    }
}
