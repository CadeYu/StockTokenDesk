package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class FinancialCoverageServiceTest {
    @Test
    void rejectsMissingOrIncorrectAdminToken() {
        FinancialCoverageService service = new FinancialCoverageService(() -> java.util.List.of(), "secret");

        assertFalse(service.isAuthorized(null));
        assertFalse(service.isAuthorized("wrong"));
        assertTrue(service.isAuthorized("secret"));
    }

    @Test
    void controllerRequiresTheExistingAssetReviewToken() throws Exception {
        FinancialCoverageService service = new FinancialCoverageService(() -> java.util.List.of(), "secret");
        FinancialCoverageController controller = new FinancialCoverageController(service);

        ResponseStatusException failure = org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class,
                () -> controller.report("wrong"));
        assertEquals(HttpStatus.FORBIDDEN, failure.getStatusCode());
        assertEquals(0, controller.report("secret").totalAssets());
    }

    @Test
    void classifiesVerifiedEtfAsFundProfileReady() {
        assertEquals(FinancialCoverageReport.Status.FUND_PROFILE_READY,
                FinancialCoverageService.classify(SecurityMaster.QualityStatus.VERIFIED,
                        SecurityFundIdentity.QualityStatus.VERIFIED, SecurityType.ETF, 0));
        assertEquals(FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED,
                FinancialCoverageService.classify(SecurityMaster.QualityStatus.VERIFIED,
                        SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, SecurityType.ETF, 0));
    }

    @Test
    void prioritizesFundReviewBeforeSecurityReviewAndFinancialAvailability() {
        assertEquals(FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED,
                FinancialCoverageService.classify(SecurityMaster.QualityStatus.UNAVAILABLE,
                        SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, null, 0));
        assertEquals(FinancialCoverageReport.Status.SECURITY_REVIEW_REQUIRED,
                FinancialCoverageService.classify(SecurityMaster.QualityStatus.REVIEW_REQUIRED,
                        SecurityFundIdentity.QualityStatus.UNAVAILABLE, null, 4));
        assertEquals(FinancialCoverageReport.Status.NO_FINANCIAL_OBSERVATION,
                FinancialCoverageService.classify(SecurityMaster.QualityStatus.VERIFIED,
                        SecurityFundIdentity.QualityStatus.UNAVAILABLE, null, 0));
        assertEquals(FinancialCoverageReport.Status.FINANCIAL_READY,
                FinancialCoverageService.classify(SecurityMaster.QualityStatus.VERIFIED,
                        SecurityFundIdentity.QualityStatus.UNAVAILABLE, null, 4));
    }
}
