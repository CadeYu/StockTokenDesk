package dev.stocktokendesk.swapindex;

import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
final class SwapIndexController {
    private static final Pattern HASH = Pattern.compile("0x[0-9a-fA-F]{64}");
    private final SwapIndexService service;

    SwapIndexController(SwapIndexService service) {
        this.service = service;
    }

    record Evidence(SwapIndexStatus status) {}

    @GetMapping("/api/chains/{chainId}/{protocol}/pools/{pool}/swap-index")
    ResponseEntity<Evidence> evidence(@PathVariable("chainId") int chainId, @PathVariable("protocol") String protocol,
                                      @PathVariable("pool") String pool, @RequestParam("height") long height,
                                      @RequestParam("blockHash") String blockHash,
                                      @RequestParam("transactionHash") String transactionHash) {
        if (height < 0 || !HASH.matcher(blockHash).matches() || !HASH.matcher(transactionHash).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid receipt anchor");
        }
        SwapIndexStatus status = service.lookup(chainId, protocol, pool, height, blockHash, transactionHash);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Evidence(status));
    }
}
