package dev.stocktokendesk.market.index;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import java.io.IOException;
import java.math.BigInteger;
import java.util.HexFormat;

final class SwapLogEncoding {
    private SwapLogEncoding() {}

    static PoolSwapEvent decode(PoolProtocol expected, RawPoolLog log) throws IOException {
        PoolLogFormat format = expected.logFormat();
        if (log.protocol() != expected || !format.matchesEvent(log.topics())) {
            throw new IOException(PoolLogValidationMessages.UNEXPECTED_SWAP_LOG_PREFIX + expected + PoolLogValidationMessages.SWAP_LOG_SUFFIX);
        }
        String data = log.data();
        int length = AbiHexFormat.HEX_PREFIX_LENGTH + format.dataWords() * AbiHexFormat.WORD_HEX_LENGTH;
        if (!MarketRpcFormats.isHexValue(data, length)) {
            throw new IOException(PoolLogValidationMessages.INVALID_SWAP_DATA);
        }
        // Both events begin with two sign-extended amounts. Validate the entire payload before reading them.
        byte[] payload = HexFormat.of().parseHex(data, AbiHexFormat.HEX_PREFIX_LENGTH, length);
        BigInteger amount0 = new BigInteger(payload, 0, AbiHexFormat.WORD_BYTES);
        BigInteger amount1 = new BigInteger(payload, AbiHexFormat.WORD_BYTES, AbiHexFormat.WORD_BYTES);
        BigInteger settlement = log.settlementTokenIsToken0() ? amount0 : amount1;
        return new PoolSwapEvent(log.chainId(), log.protocol(), log.poolId(), log.tokenAddress(),
                log.transactionHash(), log.logIndex(), log.blockNumber(), log.blockHash(), null,
                settlement.abs().toString(), amount0.toString(), amount1.toString());
    }
}
