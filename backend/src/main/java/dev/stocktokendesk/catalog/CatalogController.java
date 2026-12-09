package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/catalog")
final class CatalogController {
    private static final int MAX_QUERY_LENGTH = 256;
    private static final Logger LOG = LoggerFactory.getLogger(CatalogController.class);
    private final CatalogService service;

    CatalogController(CatalogService service) {
        this.service = service;
    }

    @GetMapping
    CatalogSearch.Result directory(@RequestParam(name = "q", defaultValue = "") String query) throws SQLException {
        if (query.length() > MAX_QUERY_LENGTH) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search text too long");
        return service.directory(query);
    }

    @GetMapping("/{chainId}/{address}")
    ResponseEntity<CatalogSearch.Result> detail(@PathVariable("chainId") int chainId,
                                               @PathVariable("address") String address) throws SQLException {
        if (chainId <= 0 || !address.matches("0x[0-9a-fA-F]{40}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token identity");
        }
        CatalogSearch.Result result = service.token(chainId, address);
        return ResponseEntity.status(result.status() == CatalogSearch.Status.NO_MATCH ? HttpStatus.NOT_FOUND : HttpStatus.OK).body(result);
    }

    @ExceptionHandler(SQLException.class)
    ProblemDetail unavailable(SQLException failure) {
        LOG.warn("Catalog read failed (SQLState={}, vendorCode={})", failure.getSQLState(), failure.getErrorCode());
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Catalog unavailable");
    }
}
