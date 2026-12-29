package dev.stocktokendesk.catalog;

import dev.stocktokendesk.api.ApiParameterNames;
import dev.stocktokendesk.api.ApiMessages;
import dev.stocktokendesk.chain.ChainIdFormat;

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
    CatalogSearch.Result directory(@RequestParam(name = ApiParameterNames.QUERY, defaultValue = "") String query) throws SQLException {
        if (query.length() > MAX_QUERY_LENGTH) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, CatalogMessages.SEARCH_TEXT_TOO_LONG);
        return service.directory(query);
    }

    @GetMapping("/coverage")
    AssetCoverageSummary coverage() throws SQLException {
        return coverageService.latestSnapshot();
    }

    @GetMapping("/{chainId}/{address}/homepage")
    AssetHomepageContext homepage(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId,
                                  @PathVariable(ApiParameterNames.ADDRESS) String address) throws SQLException {
        validateIdentity(chainId, address);
        return assetHomepageService.find(chainId, address);
    }

    @GetMapping("/{chainId}/{address}/presentation")
    AssetPresentation presentation(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId,
                                   @PathVariable(ApiParameterNames.ADDRESS) String address) throws SQLException {
        validateIdentity(chainId, address);
        return presentationService.find(chainId, address);
    }

    @GetMapping("/{chainId}/{address}/company-profile")
    CompanyProfileObservation companyProfile(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId,
                                             @PathVariable(ApiParameterNames.ADDRESS) String address) throws SQLException {
        validateIdentity(chainId, address);
        return companyProfileService.find(chainId, address);
    }

    @GetMapping("/{chainId}/{address}/financial-metrics")
    List<FinancialMetricObservation> financialMetrics(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId,
                                                     @PathVariable(ApiParameterNames.ADDRESS) String address) throws SQLException {
        validateIdentity(chainId, address);
        return financialMetricService.findAll(chainId, address);
    }

    private static void validateIdentity(int chainId, String address) {
        if (!ChainIdFormat.isValid(chainId) || !CatalogIdentity.isTokenAddress(address)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ApiMessages.INVALID_TOKEN_IDENTITY);
        }
    }

    @GetMapping("/{chainId}/{address}")
    ResponseEntity<CatalogSearch.Result> detail(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId,
                                               @PathVariable(ApiParameterNames.ADDRESS) String address) throws SQLException {
        validateIdentity(chainId, address);
        CatalogSearch.Result result = service.token(chainId, address);
        return ResponseEntity.status(result.status() == CatalogSearch.Status.NO_MATCH ? HttpStatus.NOT_FOUND : HttpStatus.OK).body(result);
    }
}
