package dev.stocktokendesk.market.range;

import dev.stocktokendesk.api.ApiParameterNames;
import dev.stocktokendesk.market.poolindex.IndexedPool;
import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.market.poolindex.PoolLedger.Gap;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import dev.stocktokendesk.market.quote.QuoteTerms.Asset;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class RangeAnalysisService {
    private static final int OPPOSITE_SIGN_PRODUCT = -1;
    private static final Pattern PRICE = Pattern.compile("[0-9]{1," + RangeAnalysisLimits.MAX_PRICE_DIGITS
            + "}(?:\\.[0-9]{1," + RangeAnalysisLimits.MAX_PRICE_DIGITS + "})?");
    private final RangeAnalysisMapper mapper;
    private final TimeRangeResolver timeResolver;

    @Autowired
    RangeAnalysisService(RangeAnalysisMapper mapper, TimeRangeResolver timeResolver) {
        this.mapper = mapper;
        this.timeResolver = timeResolver;
    }

    enum Coverage { COMPLETE, PARTIAL, REORG_PENDING, TIME_COVERAGE_UNKNOWN }
    record Swap(long height, String transactionHash, int logIndex, String stockAmountRaw, String settlementAmountRaw,
                String executionPrice, Boolean inRange) {}
    record Report(int chainId, String pool, Asset stock, Asset settlement, Long fromBlock, Long toBlock,
                  String lower, String upper, Coverage coverage, List<Gap> gaps, Integer insideCount,
                  Integer outsideCount, Integer unclassifiedCount, List<Swap> swaps) {}
    record TimeReport(String fromTime, String normalizedFromTime, String toTime, String normalizedToTime,
                      Long resolvedFromBlock, Long resolvedToBlock, Report analysis) {}
    private record PriceBounds(BigDecimal lower, BigDecimal upper) {}

    Report analyze(int chainId, String pool, long from, long to, String lower, String upper) {
        VerifiedRoute route = route(chainId, pool);
        validateBlockRange(from, to);
        PriceBounds bounds = prices(lower, upper);
        return analyzeResolved(route, from, to, lower, upper, bounds.lower(), bounds.upper());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TimeReport analyzeTime(int chainId, String pool, String fromText, String toText, String lower, String upper) {
        VerifiedRoute route = route(chainId, pool);
        Instant from = parseTime(fromText, ApiParameterNames.FROM_TIME);
        Instant to = parseTime(toText, ApiParameterNames.TO_TIME);
        if (from.isAfter(to)) throw bad(RangeAnalysisMessages.fromTimeOrder());
        PriceBounds bounds = prices(lower, upper);
        if (Duration.between(from, to).compareTo(RangeAnalysisLimits.MAX_TIME_WINDOW) > 0) {
            throw bad(RangeAnalysisMessages.maximumTimeWindow(RangeAnalysisLimits.MAX_TIME_WINDOW));
        }
        TimeRangeResolver.Resolution resolution = timeResolver.resolve(new IndexedPool(chainId, route.poolId()), from, to);
        Report report;
        if (resolution.fromBlock() == null) {
            Coverage coverage = resolution.coverage();
            Integer count = coverage == Coverage.COMPLETE
                    ? Integer.valueOf(RangeAnalysisLimits.ZERO_SWAP_COUNT) : null;
            report = new Report(chainId, route.poolId(), route.stock(), route.settlement(), null, null, lower, upper,
                    coverage, List.of(), count, count, count, List.of());
        } else {
            report = analyzeResolved(route, resolution.fromBlock(), resolution.toBlock(), lower, upper,
                    bounds.lower(), bounds.upper());
        }
        return new TimeReport(fromText, from.toString(), toText, to.toString(), resolution.fromBlock(), resolution.toBlock(), report);
    }

    private Report analyzeResolved(VerifiedRoute route, long from, long to, String lower, String upper,
                                   BigDecimal low, BigDecimal high) {
        List<RangeAnalysisMapper.Row> rows = mapper.snapshot(new IndexedPool(route.chainId(), route.poolId()), from, to,
                RangeAnalysisLimits.MAX_ROWS_PROBE);
        if (rows.size() > RangeAnalysisLimits.MAX_ROWS) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, RangeAnalysisMessages.tooManyRows());
        }
        ArrayList<Gap> gaps = new ArrayList<Gap>();
        ArrayList<Swap> swaps = new ArrayList<Swap>();
        long last = BlockNumberFormat.before(from);
        int inside = 0, outside = 0;
        for (RangeAnalysisMapper.Row row : rows) {
            if (row.height() == null) continue;
            if (last < BlockNumberFormat.before(row.height())) {
                gaps.add(new Gap(BlockNumberFormat.after(last), BlockNumberFormat.before(row.height())));
            }
            last = row.height();
            if (row.transactionHash() == null) continue;
            Swap swap = classify(row, route, low, high);
            swaps.add(swap);
            if (Boolean.TRUE.equals(swap.inRange())) inside++;
            if (Boolean.FALSE.equals(swap.inRange())) outside++;
        }
        if (last < to) gaps.add(new Gap(BlockNumberFormat.after(last), to));
        Coverage coverage = rows.getFirst().pending() ? Coverage.REORG_PENDING : gaps.isEmpty() ? Coverage.COMPLETE : Coverage.PARTIAL;
        boolean complete = coverage == Coverage.COMPLETE;
        return new Report(route.chainId(), route.poolId(), route.stock(), route.settlement(), from, to, lower, upper,
                coverage, gaps, complete ? inside : null, complete ? outside : null,
                complete ? swaps.size() - inside - outside : null, swaps);
    }

    private static VerifiedRoute route(int chainId, String pool) {
        return VerifiedRoutes.REGISTRY.forPool(chainId, UniswapProtocol.V3, pool);
    }

    private static void validateBlockRange(long from, long to) {
        if (!BlockNumberFormat.isValid(from) || to < from || to - from >= RangeAnalysisLimits.MAX_BLOCKS) {
            throw bad(RangeAnalysisMessages.blockRange(RangeAnalysisLimits.MAX_BLOCKS));
        }
    }

    private static PriceBounds prices(String lower, String upper) {
        BigDecimal low = price(lower);
        BigDecimal high = price(upper);
        if (low.signum() <= 0 || low.compareTo(high) >= 0) throw bad(RangeAnalysisMessages.priceOrder());
        return new PriceBounds(low, high);
    }

    private static Instant parseTime(String text, String parameter) {
        if (text == null) throw bad(RangeAnalysisMessages.missingParameter(parameter));
        try {
            Instant instant = OffsetDateTime.parse(text).toInstant();
            if (instant.getNano() != 0) throw bad(RangeAnalysisMessages.wholeSecondParameter(parameter));
            return instant;
        } catch (DateTimeParseException failure) {
            throw bad(RangeAnalysisMessages.isoTimeParameter(parameter));
        }
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static BigDecimal price(String text) {
        if (text == null || !PRICE.matcher(text).matches()) throw bad(RangeAnalysisMessages.priceFormat());
        return new BigDecimal(text);
    }

    private static Swap classify(RangeAnalysisMapper.Row row, VerifiedRoute route, BigDecimal lower, BigDecimal upper) {
        boolean stockFirst = route.zeroForOne(false);
        String stockRaw = stockFirst ? row.amount0() : row.amount1();
        String settlementRaw = stockFirst ? row.amount1() : row.amount0();
        BigDecimal stock = new BigDecimal(stockRaw).movePointLeft(route.stock().decimals());
        BigDecimal settlement = new BigDecimal(settlementRaw).movePointLeft(route.settlement().decimals());
        if (stock.signum() * settlement.signum() != OPPOSITE_SIGN_PRODUCT) {
            return new Swap(row.height(), row.transactionHash(), row.logIndex(), stockRaw, settlementRaw, null, null);
        }
        stock = stock.abs();
        settlement = settlement.abs();
        boolean inside = settlement.compareTo(lower.multiply(stock)) >= 0 && settlement.compareTo(upper.multiply(stock)) <= 0;
        String display = settlement.divide(stock, MathContext.DECIMAL128).stripTrailingZeros().toPlainString();
        return new Swap(row.height(), row.transactionHash(), row.logIndex(), stockRaw, settlementRaw, display, inside);
    }
}
