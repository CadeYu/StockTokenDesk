package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/financial-coverage")
final class FinancialCoverageController {
    private static final String ADMIN_TOKEN_HEADER = "X-Asset-Review-Token";
    private final FinancialCoverageService service;

    FinancialCoverageController(FinancialCoverageService service) {
        this.service = service;
    }

    @GetMapping
    FinancialCoverageReport report(@RequestHeader(name = ADMIN_TOKEN_HEADER, required = false) String token)
            throws SQLException {
        if (!service.isAuthorized(token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Asset review authorization required");
        }
        return service.latest();
    }
}
