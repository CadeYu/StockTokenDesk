package dev.stocktokendesk.market.poolindex;

import dev.stocktokendesk.chain.BlockNumberFormat;
import java.util.List;

import java.io.IOException;
import java.sql.SQLException;

public final class PoolScanner {
    private final PoolChain chain;
    private final PoolLedger ledger;

    public PoolScanner(PoolChain chain, PoolLedger ledger) {
        this.chain = chain;
        this.ledger = ledger;
    }

    public void scan(long from, long to) throws SQLException, IOException {
        requireWindow(from, to);
        try (PoolLedger.Session session = ledger.open()) {
            PoolChain.Header tip = session.tip();
            if (tip != null && ((from <= tip.height() && session.at(from) == null)
                    || from > PoolBlockBoundaries.after(tip.height()))) {
                throw new IllegalArgumentException("Requested start is outside the contiguous scan window");
            }
            if (tip != null && !chain.header(tip.height()).hash().equals(tip.hash())) {
                session.beginReorg();
                long keepThrough = commonAncestor(session, tip);
                session.rewind(keepThrough);
                tip = session.tip();
                session.finishReorg();
                // The shared parent may precede the first locally stored header.
                if (tip == null) from = PoolBlockBoundaries.after(keepThrough);
            } else if (session.reorgPending()) {
                session.finishReorg();
            }
            long next = tip == null ? from : PoolBlockBoundaries.after(tip.height());
            PoolChain.Header previous = tip;
            for (long height = next; height <= to; height++) {
                PoolChain.Header block = chain.header(height);
                if (previous != null && !block.parentHash().equals(previous.hash())) {
                    session.beginReorg();
                    throw new IOException("Chain changed before block " + height + "; resume the scan");
                }
                List<PoolChain.Swap> swaps = chain.swaps(block);
                if (!chain.header(height).hash().equals(block.hash())) {
                    throw new IOException("Chain changed while reading block " + height + "; resume the scan");
                }
                session.append(block, swaps);
                previous = block;
            }
        }
    }

    private long commonAncestor(PoolLedger.Session session, PoolChain.Header stored) throws IOException, SQLException {
        while (stored != null) {
            PoolChain.Header current = chain.header(stored.height());
            if (stored.hash().equals(current.hash())) return stored.height();
            if (stored.parentHash().equals(current.parentHash())) return PoolBlockBoundaries.before(stored.height());
            stored = session.at(PoolBlockBoundaries.before(stored.height()));
        }
        throw new IOException("Fork predates coverage; rebuild from a trusted block in a fresh index database");
    }

    static void requireWindow(long from, long to) {
        if (!BlockNumberFormat.isValid(from) || from > to || PoolBlockBoundaries.isUnbounded(to)) {
            throw new IllegalArgumentException("Invalid block range");
        }
    }
}
