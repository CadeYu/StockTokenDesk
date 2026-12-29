package dev.stocktokendesk.swapindex;

import dev.stocktokendesk.api.ApiParameterNames;
import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
final class SwapIndexController {
    private final SwapIndexService service;

    SwapIndexController(SwapIndexService service) {
        this.service = service;
    }

    record Evidence(SwapIndexStatus status) {}

    @GetMapping("/api/chains/{chainId}/{protocol}/pools/{pool}/swap-index")
    ResponseEntity<Evidence> evidence(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId, @PathVariable(ApiParameterNames.PROTOCOL) String protocol,
                                      @PathVariable(ApiParameterNames.POOL) String pool, @RequestParam(ApiParameterNames.HEIGHT) long height,
                                      @RequestParam(ApiParameterNames.BLOCK_HASH) String blockHash,
                                      @RequestParam(ApiParameterNames.TRANSACTION_HASH) String transactionHash) {
        if (!BlockNumberFormat.isValid(height) || !MarketRpcFormats.HASH.matcher(blockHash).matches()
                || !MarketRpcFormats.HASH.matcher(transactionHash).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, SwapIndexMessages.INVALID_RECEIPT_ANCHOR);
        }
        SwapIndexStatus status = service.lookup(chainId, protocol, pool, height, blockHash, transactionHash);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Evidence(status));
    }
}
