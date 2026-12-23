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
@RequestMapping("/api/admin/asset-presentations")
final class AssetPresentationReviewController {
    private static final String ADMIN_TOKEN_HEADER = "X-Asset-Review-Token";
    private final AssetPresentationReviewService service;

    AssetPresentationReviewController(AssetPresentationReviewService service) {
        this.service = service;
    }

    @GetMapping("/queue")
    List<AssetPresentationReview> queue(@RequestHeader(name = ADMIN_TOKEN_HEADER, required = false) String token)
            throws SQLException {
        requireToken(token);
        return service.queue();
    }

    @GetMapping("/{chainId}/{address}")
    AssetPresentationReview find(@PathVariable int chainId, @PathVariable String address,
                                 @RequestHeader(name = ADMIN_TOKEN_HEADER, required = false) String token)
            throws SQLException {
        requireToken(token);
        return service.find(chainId, address);
    }

    @PostMapping("/{chainId}/{address}/review")
    AssetPresentationReview review(@PathVariable int chainId, @PathVariable String address,
                                   @RequestBody ReviewRequest request,
                                   @RequestHeader(name = ADMIN_TOKEN_HEADER, required = false) String token)
            throws SQLException {
        requireToken(token);
        AssetPresentation.ReviewStatus targetStatus;
        try {
            targetStatus = AssetPresentation.ReviewStatus.valueOf(request.targetStatus().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown review status");
        }
        return service.review(chainId, address, targetStatus, request.reviewer(), request.reason());
    }

    private void requireToken(String token) {
        if (!service.isAuthorized(token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Asset review authorization required");
        }
    }

    record ReviewRequest(String targetStatus, String reviewer, String reason) {
    }
}
