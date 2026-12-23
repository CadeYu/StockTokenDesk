package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/security-master-reviews")
final class SecurityMasterReviewController {
    private static final String ADMIN_TOKEN_HEADER = "X-Asset-Review-Token";
    private final SecurityMasterReviewService service;

    SecurityMasterReviewController(SecurityMasterReviewService service) {
        this.service = service;
    }

    @GetMapping("/queue")
    List<SecurityMasterReview> queue(@RequestHeader(name = ADMIN_TOKEN_HEADER, required = false) String token)
            throws SQLException {
        requireToken(token);
        return service.queue();
    }

    @GetMapping("/{chainId}/{address}")
    SecurityMasterReview find(@PathVariable int chainId, @PathVariable String address,
                              @RequestHeader(name = ADMIN_TOKEN_HEADER, required = false) String token)
            throws SQLException {
        requireToken(token);
        return service.find(chainId, address);
    }

    @PostMapping("/{chainId}/{address}/review")
    SecurityMasterReview review(@PathVariable int chainId, @PathVariable String address,
                                @RequestBody SecurityMasterReviewService.ReviewRequest request,
                                @RequestHeader(name = ADMIN_TOKEN_HEADER, required = false) String token)
            throws SQLException {
        requireToken(token);
        return service.review(chainId, address, request);
    }

    private void requireToken(String token) {
        if (!service.isAuthorized(token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Asset review authorization required");
        }
    }
}
