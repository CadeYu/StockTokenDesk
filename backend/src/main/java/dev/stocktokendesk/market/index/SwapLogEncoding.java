package dev.stocktokendesk.market.index;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.HexFormat;

final class SwapLogEncoding {
    private SwapLogEncoding() {
    }

    static byte[] decodePayload(String data, int words) throws IOException {
        if (!MarketRpcFormats.isHexValue(data,
                AbiHexFormat.HEX_PREFIX_LENGTH + words * AbiHexFormat.WORD_BYTES * AbiHexFormat.BYTE_HEX_LENGTH)) {
            throw new IOException("Invalid Swap data length");
        }
        try {
            return HexFormat.of().parseHex(data, AbiHexFormat.HEX_PREFIX_LENGTH, data.length());
        } catch (IllegalArgumentException invalidHex) {
            throw new IOException("Invalid Swap data encoding", invalidHex);
        }
    }

    static byte[] nextWord(ByteBuffer buffer) {
        byte[] word = new byte[AbiHexFormat.WORD_BYTES];
        buffer.get(word);
        return word;
    }

    static String absolute(BigInteger amount) {
        return amount.abs().toString();
    }
}
