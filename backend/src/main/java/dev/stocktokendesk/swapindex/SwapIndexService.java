package dev.stocktokendesk.swapindex;

import dev.stocktokendesk.api.RequestContextFields;
import java.util.Optional;

import dev.stocktokendesk.market.poolindex.IndexedPool;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
final class SwapIndexService {
    private static final Logger LOG = LoggerFactory.getLogger(SwapIndexService.class);
    private final SwapIndexMapper mapper;

    SwapIndexService(SwapIndexMapper mapper) {
        this.mapper = mapper;
    }

    SwapIndexStatus lookup(int chainId, String protocol, String address, long height, String blockHash, String txHash) {
        if (!UniswapProtocol.V3.wireName().equals(protocol)) return SwapIndexStatus.UNKNOWN;
        Optional<IndexedPool> pool = IndexedPool.verified(chainId, address);
        if (pool.isEmpty()) return SwapIndexStatus.UNKNOWN;
        try {
            SwapIndexMapper.Observation observation = mapper.observe(pool.get(), height, blockHash, txHash);
            if (observation.reorgPending()) return SwapIndexStatus.UNKNOWN;
            if (observation.matched()) return SwapIndexStatus.INDEXED;
            if (observation.tip() != null && observation.tip() < height) return SwapIndexStatus.AWAITING_INDEX;
            return SwapIndexStatus.UNKNOWN;
        } catch (DataAccessException failure) {
            LOG.warn("Receipt index read failed requestId={} chainId={} height={} error={}",
                    MDC.get(RequestContextFields.REQUEST_ID), chainId, height, failure.getClass().getSimpleName());
            return SwapIndexStatus.UNKNOWN;
        }
    }
}
