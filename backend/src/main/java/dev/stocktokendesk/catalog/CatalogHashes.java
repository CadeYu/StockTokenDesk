package dev.stocktokendesk.catalog;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;

final class CatalogHashes {
    private static final String SHA_256 = "SHA-256";
    private static final Comparator<RhjSnapshot.Token> TOKEN_ORDER = Comparator
            .comparingInt(RhjSnapshot.Token::chainId).thenComparing(RhjSnapshot.Token::contractAddress);

    private CatalogHashes() {
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance(SHA_256);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(SHA_256 + " is unavailable", exception);
        }
    }

    // Published snapshots depend on this field order and length-prefixed UTF-8 encoding.
    static byte[] fingerprint(RhjSnapshot snapshot) {
        MessageDigest digest = sha256();
        append(digest, snapshot.observedDate().toString());
        for (RhjSnapshot.Token token : snapshot.tokens().stream().sorted(TOKEN_ORDER).toList()) {
            append(digest, Integer.toString(token.chainId()));
            append(digest, token.contractAddress());
            append(digest, token.rhjUid());
            append(digest, token.ticker());
            append(digest, token.tokenName());
        }
        return digest.digest();
    }

    private static void append(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }
}
