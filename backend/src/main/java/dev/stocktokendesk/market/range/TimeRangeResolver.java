package dev.stocktokendesk.market.range;

import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.market.poolindex.IndexedPool;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static dev.stocktokendesk.market.range.RangeAnalysisService.Coverage;

@Component
final class TimeRangeResolver {
    record Resolution(Coverage coverage, Long fromBlock, Long toBlock) {}
    private final TimeRangeMapper mapper;

    TimeRangeResolver(TimeRangeMapper mapper) {
        this.mapper = mapper;
    }

    Resolution resolve(IndexedPool pool, Instant from, Instant to) {
        long start = from.getEpochSecond(), end = to.getEpochSecond();
        TimeRangeMapper.Guards guards = mapper.guards(pool, start, end);
        if (guards.pending()) return new Resolution(Coverage.REORG_PENDING, null, null);
        if (guards.beforeHeight() == null || guards.afterHeight() == null || guards.beforeHeight() >= guards.afterHeight()) {
            return new Resolution(Coverage.TIME_COVERAGE_UNKNOWN, null, null);
        }
        long count = guards.afterHeight() - guards.beforeHeight() - BlockNumberFormat.BLOCK_DISTANCE;
        if (count == RangeAnalysisLimits.NO_RESOLVED_BLOCKS) {
            return new Resolution(Coverage.COMPLETE, null, null);
        }
        if (count > RangeAnalysisLimits.MAX_BLOCKS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Time window spans more than " + RangeAnalysisLimits.MAX_BLOCKS + " blocks");
        }
        long first = BlockNumberFormat.after(guards.beforeHeight()),
                last = BlockNumberFormat.before(guards.afterHeight());
        if (mapper.matchingBlocks(pool, first, last, start, end) != count) {
            return new Resolution(Coverage.TIME_COVERAGE_UNKNOWN, null, null);
        }
        return new Resolution(Coverage.COMPLETE, first, last);
    }
}
