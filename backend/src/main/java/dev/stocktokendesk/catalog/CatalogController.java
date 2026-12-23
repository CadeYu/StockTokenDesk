package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/catalog")
final class CatalogController {
    private static final int MAX_QUERY_LENGTH = 256;
    private final CatalogService service;
    private final AssetPresentationService presentationService;
    private final AssetCoverageService coverageService;
    private final CompanyProfileService companyProfileService;
    private final FinancialMetricService financialMetricService;
    private final AssetHomepageService assetHomepageService;

    CatalogController(CatalogService service, AssetPresentationService presentationService,
                      AssetCoverageService coverageService, CompanyProfileService companyProfileService,
                      FinancialMetricService financialMetricService, AssetHomepageService assetHomepageService) {
        this.service = service;
        this.presentationService = presentationService;
        this.coverageService = coverageService;
        this.companyProfileService = companyProfileService;
        this.financialMetricService = financialMetricService;
        this.assetHomepageService = assetHomepageService;
    }

    @GetMapping
    CatalogSearch.Result directory(@RequestParam(name = "q", defaultValue = "") String query) throws SQLException {
        if (query.length() > MAX_QUERY_LENGTH) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search text too long");
        return service.directory(query);
    }

    @GetMapping("/coverage")
    AssetCoverageSummary coverage() throws SQLException {
        return coverageService.latestSnapshot();
    }

    @GetMapping("/{chainId}/{address}/homepage")
    AssetHomepageContext homepage(@PathVariable("chainId") int chainId,
                                  @PathVariable("address") String address) throws SQLException {
        validateIdentity(chainId, address);
        return assetHomepageService.find(chainId, address);
    }

    @GetMapping("/{chainId}/{address}/presentation")
    AssetPresentation presentation(@PathVariable("chainId") int chainId,
                                   @PathVariable("address") String address) throws SQLException {
        if (chainId <= 0 || !address.matches("0x[0-9a-fA-F]{40}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token identity");
        }
        return presentationService.find(chainId, address);
    }

    @GetMapping("/{chainId}/{address}/company-profile")
    CompanyProfileObservation companyProfile(@PathVariable("chainId") int chainId,
                                             @PathVariable("address") String address) throws SQLException {
        if (chainId <= 0 || !address.matches("0x[0-9a-fA-F]{40}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token identity");
        }
        return companyProfileService.find(chainId, address);
    }

    @GetMapping("/{chainId}/{address}/financial-metrics")
    List<FinancialMetricObservation> financialMetrics(@PathVariable("chainId") int chainId,
                                                     @PathVariable("address") String address) throws SQLException {
        if (chainId <= 0 || !address.matches("0x[0-9a-fA-F]{40}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token identity");
        }
        return financialMetricService.findAll(chainId, address);
    }

    private static void validateIdentity(int chainId, String address) {
        if (chainId <= 0 || !address.matches("0x[0-9a-fA-F]{40}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token identity");
        }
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
}
