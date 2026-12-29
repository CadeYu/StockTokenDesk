package dev.stocktokendesk.catalog;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class AssetHomepageService {
    private static final String RHJ_CATALOG_SOURCE = "RHJ asset catalog and on-chain uid()";
    private static final String RHJ_CATALOG_URL = "/rhj/assets";
    private static final String MARKET_PAGE_SOURCE = "StockTokenDesk market page";

    private final CatalogService catalog;
    private final AssetPresentationService presentationService;
    private final CompanyProfileService companyProfileService;
    private final FinancialMetricService financialMetricService;
    private final SecurityMasterService securityMasterService;
    private final SecurityFundIdentityMapper fundIdentityMapper;
    private final FinancialPresentationPolicyMapper financialPresentationPolicyMapper;

    AssetHomepageService(CatalogService catalog, AssetPresentationService presentationService,
                         CompanyProfileService companyProfileService, FinancialMetricService financialMetricService,
                         SecurityMasterService securityMasterService,
                         SecurityFundIdentityMapper fundIdentityMapper,
                         FinancialPresentationPolicyMapper financialPresentationPolicyMapper) {
        this.catalog = catalog;
        this.presentationService = presentationService;
        this.companyProfileService = companyProfileService;
        this.financialMetricService = financialMetricService;
        this.securityMasterService = securityMasterService;
        this.fundIdentityMapper = fundIdentityMapper;
        this.financialPresentationPolicyMapper = financialPresentationPolicyMapper;
    }

    AssetHomepageContext find(int chainId, String address) throws SQLException {
        CatalogSearch.Result result = catalog.token(chainId, address);
        if (result.status() == CatalogSearch.Status.NO_SNAPSHOT) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog snapshot unavailable");
        }
        if (result.status() == CatalogSearch.Status.NO_MATCH || result.candidates().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown token");
        }

        CatalogSearch.Candidate token = result.candidates().getFirst();
        return homepage(token, securityMasterService.find(chainId, address));
    }

    AssetHomepageContext homepage(CatalogSearch.Candidate token, Optional<SecurityMaster> securityMaster) throws SQLException {
        int chainId = token.chainId();
        String address = token.contractAddress();
        AssetHomepageContext.SectionStatus poolDiscoveryStatus = new AssetHomepageContext.SectionStatus(
                AssetHomepageContext.Status.AVAILABLE, MARKET_PAGE_SOURCE, null, null,
                "Pool discovery runs on the market page and reports protocol-specific pools separately.");
        AssetHomepageContext.SectionStatus tradingCapabilityStatus = new AssetHomepageContext.SectionStatus(
                AssetHomepageContext.Status.REVIEW_REQUIRED, MARKET_PAGE_SOURCE, null, null,
                "An executable quote, selected pool, user qualification, and current liquidity must be checked before signing.");

        if (hasIssuerConflict(token, securityMaster)) {
            String reason = "The RHJ token identity conflicts with the local issuer mapping. Issuer content is withheld pending review.";
            AssetHomepageContext.SectionStatus review = new AssetHomepageContext.SectionStatus(
                    AssetHomepageContext.Status.REVIEW_REQUIRED, RHJ_CATALOG_SOURCE, RHJ_CATALOG_URL, null, reason);
            CatalogSearch.Candidate reviewedToken = new CatalogSearch.Candidate(chainId, address, token.rhjUid(),
                    token.ticker(), token.tokenName(), CatalogSearch.MappingStatus.REVIEW_REQUIRED);
            return new AssetHomepageContext(reviewedToken, AssetPresentationService.fallback(token), null, true,
                    CompanyProfileService.unavailable(token), null, List.of(),
                    new AssetHomepageContext.FinancialPresentation(AssetHomepageContext.DisplayStatus.ISSUER_REVIEW_REQUIRED,
                            "Issuer identity under review", reason, RHJ_CATALOG_SOURCE, RHJ_CATALOG_URL, null),
                    review, review, review, review, review, poolDiscoveryStatus, tradingCapabilityStatus,
                    new AssetHomepageContext.DataQualitySummary(review.status(), reason));
        }
        AssetPresentation presentation = presentationService.find(chainId, address);
        CompanyProfileObservation companyProfile = companyProfileService.find(chainId, address);
        presentation = identityPresentation(presentation, companyProfile);
        List<FinancialMetricObservation> financialMetrics = financialMetricService.findAll(chainId, address);
        AssetHomepageContext.FundIdentityPresentation fundIdentity = fundIdentityPresentation(
                fundIdentityMapper.findIdentity(chainId, address));
        FinancialPresentationPolicyMapper.Row policy = financialPresentationPolicyMapper.find(chainId, address);
        AssetHomepageContext.FinancialPresentation financialPresentation = financialPresentation(
                financialMetrics, fundIdentity, policy);

        AssetHomepageContext.SectionStatus underlyingSecurity = securityStatus(securityMaster);
        AssetHomepageContext.SectionStatus presentationStatus = presentationStatus(presentation);
        AssetHomepageContext.SectionStatus companyProfileStatus = companyProfileStatus(companyProfile);
        AssetHomepageContext.SectionStatus financialMetricsStatus = financialMetricsStatus(financialMetrics, fundIdentity);
        AssetHomepageContext.SectionStatus filingStatus = filingStatus(financialMetrics, fundIdentity);
        return new AssetHomepageContext(token, presentation, EditorialScenes.forToken(token), false, companyProfile, fundIdentity, financialMetrics,
                financialPresentation, underlyingSecurity, presentationStatus, companyProfileStatus, financialMetricsStatus,
                filingStatus, poolDiscoveryStatus, tradingCapabilityStatus,
                overallQuality(token, underlyingSecurity, presentationStatus, companyProfileStatus, financialMetricsStatus, fundIdentity));
    }

    // RHJ identifies this contract as EchoStar (ISIN US2787681061); ticker SATS also appears on a Strive security.
    static boolean hasIssuerConflict(CatalogSearch.Candidate token, Optional<SecurityMaster> master) {
        if (token.chainId() != MAINNET_ID || !ISSUER_CONFLICT_TOKEN_ADDRESS.equalsIgnoreCase(token.contractAddress())) {
            return false;
        }
        return master.filter(AssetHomepageService::isIssuerConflictIdentity).isPresent();
    }

    private static boolean isIssuerConflictIdentity(SecurityMaster identity) {
        return ISSUER_CONFLICT_CIK.equals(normalizeCik(identity.cik()))
                || ISSUER_CONFLICT_LEGAL_NAMES.contains(normalizeLegalName(identity.legalName()));
    }

    private static String normalizeCik(String cik) {
        if (cik == null || cik.isBlank()) {
            return null;
        }
        return cik.replaceFirst("^0+(?!$)", "");
    }

    private static String normalizeLegalName(String legalName) {
        return legalName == null ? null : legalName.trim().toUpperCase(Locale.ROOT);
    }

    static AssetHomepageContext.FundIdentityPresentation fundIdentityPresentation(
            SecurityFundIdentityMapper.Row row) {
        if (row == null) {
            return null;
        }
        SecurityFundIdentity.QualityStatus qualityStatus =
                row.qualityStatus();
        AssetHomepageContext.Status displayStatus = switch (qualityStatus) {
            case VERIFIED -> AssetHomepageContext.Status.VERIFIED;
            case REVIEW_REQUIRED -> AssetHomepageContext.Status.REVIEW_REQUIRED;
            case UNAVAILABLE -> AssetHomepageContext.Status.UNAVAILABLE;
        };
        String reason = row.reason();
        if (reason == null || reason.isBlank()) {
            reason = switch (qualityStatus) {
                case VERIFIED -> "The SEC fund identity has been approved for public display.";
                case REVIEW_REQUIRED -> "The SEC fund identity is available as evidence but still requires review.";
                case UNAVAILABLE -> "No usable SEC fund identity is available for this token.";
            };
        }
        return new AssetHomepageContext.FundIdentityPresentation(row.ticker(), row.registrantCik(), row.seriesId(),
                row.classId(), row.sourceName(), row.sourceUrl(), row.observedAt() == null ? null : row.observedAt().toInstant(),
                qualityStatus, displayStatus, reason);
    }

    static AssetPresentation identityPresentation(AssetPresentation presentation,
                                                   CompanyProfileObservation profile) {
        if (presentation.qualityStatus() != AssetPresentation.QualityStatus.FALLBACK
                || profile.qualityStatus() == CompanyProfileObservation.QualityStatus.UNAVAILABLE) {
            return presentation;
        }
        String companyName = firstNonBlank(profile.displayName(), profile.legalName(), presentation.companyName());
        String exchange = firstNonBlank(profile.exchange(), presentation.exchange());
        String sector = firstNonBlank(profile.sector(), presentation.sector());
        boolean generatedMark = "STOCKTOKENDESK_GENERATED_MARK".equals(presentation.sourceName());
        String summary = generatedMark
                ? "Verified company identity is available from " + profile.source()
                        + ". The page uses an internal ticker mark until an external Logo source is approved."
                : "Verified company identity is available from " + profile.source()
                        + ". Brand assets and descriptive profile are pending curation.";
        String sourceName = generatedMark ? presentation.sourceName() : profile.source();
        String sourceUrl = generatedMark ? presentation.sourceUrl() : profile.sourceUrl();
        return new AssetPresentation(presentation.chainId(), presentation.contractAddress(), presentation.ticker(),
                companyName, exchange, sector, summary, presentation.motif(), presentation.logoSrc(), presentation.theme(),
                presentation.filingLabel(), profile.observedAt(), presentation.qualityStatus(), sourceName,
                sourceUrl, presentation.reviewStatus(), presentation.reviewedAt(), presentation.reviewedBy());
    }

    private static String firstNonBlank(String first, String second) {
        return firstNonBlank(first, second, "");
    }

    private static String firstNonBlank(String first, String second, String fallback) {
        if (first != null && !first.isBlank()) return first;
        if (second != null && !second.isBlank()) return second;
        return fallback;
    }

    private static AssetHomepageContext.SectionStatus securityStatus(Optional<SecurityMaster> securityMaster) {
        if (securityMaster.isEmpty()) {
            return new AssetHomepageContext.SectionStatus(AssetHomepageContext.Status.REVIEW_REQUIRED,
                    RHJ_CATALOG_SOURCE, RHJ_CATALOG_URL, null,
                    "The token is present in the RHJ catalog, but no approved underlying security mapping is stored.");
        }
        SecurityMaster value = securityMaster.get();
        AssetHomepageContext.Status status = switch (value.qualityStatus()) {
            case VERIFIED -> AssetHomepageContext.Status.VERIFIED;
            case REVIEW_REQUIRED -> AssetHomepageContext.Status.REVIEW_REQUIRED;
            case UNAVAILABLE -> AssetHomepageContext.Status.UNAVAILABLE;
        };
        return new AssetHomepageContext.SectionStatus(status, value.sourceName(), value.sourceUrl(), value.observedAt(),
                status == AssetHomepageContext.Status.VERIFIED
                        ? "The underlying security mapping has an approved source."
                        : "The underlying security mapping still requires review.");
    }

    private static AssetHomepageContext.SectionStatus presentationStatus(AssetPresentation presentation) {
        AssetHomepageContext.Status status = presentation.qualityStatus() == AssetPresentation.QualityStatus.VERIFIED
                && presentation.reviewStatus() == AssetPresentation.ReviewStatus.APPROVED
                ? AssetHomepageContext.Status.VERIFIED : AssetHomepageContext.Status.FALLBACK;
        String reason = status == AssetHomepageContext.Status.VERIFIED
                ? "The presentation passed the controlled review gate."
                : "GENERATED_MARK".equals(presentation.motif())
                        ? "The page uses an internal ticker mark. External brand evidence is not approved."
                        : "Brand presentation is not approved. The page uses a generic theme and does not infer company branding.";
        return new AssetHomepageContext.SectionStatus(status, presentation.sourceName(), presentation.sourceUrl(),
                presentation.reviewedAt(), reason);
    }

    private static AssetHomepageContext.SectionStatus companyProfileStatus(CompanyProfileObservation profile) {
        AssetHomepageContext.Status status = switch (profile.qualityStatus()) {
            case CURATED -> AssetHomepageContext.Status.CURATED;
            case VERIFIED -> AssetHomepageContext.Status.VERIFIED;
            case UNAVAILABLE -> AssetHomepageContext.Status.UNAVAILABLE;
        };
        return new AssetHomepageContext.SectionStatus(status, profile.source(), profile.sourceUrl(), profile.observedAt(),
                status == AssetHomepageContext.Status.UNAVAILABLE
                        ? "No approved company profile is stored for this token."
                        : "The company profile has a recorded source and observation time.");
    }

    static AssetHomepageContext.FinancialPresentation financialPresentation(
            List<FinancialMetricObservation> metrics,
            AssetHomepageContext.FundIdentityPresentation fundIdentity,
            FinancialPresentationPolicyMapper.Row policy) {
        if (fundIdentity != null) {
            if (fundIdentity.qualityStatus() == SecurityFundIdentity.QualityStatus.VERIFIED) {
                return new AssetHomepageContext.FinancialPresentation(
                        AssetHomepageContext.DisplayStatus.NOT_APPLICABLE_TO_FUND,
                        "Fund profile instead of company financials",
                        "This asset is a verified fund. Company Revenue, Net income, EPS, and Operating margin do not apply here.",
                        fundIdentity.sourceName(), fundIdentity.sourceUrl(), fundIdentity.observedAt());
            }
            return new AssetHomepageContext.FinancialPresentation(
                    AssetHomepageContext.DisplayStatus.FUND_PROFILE_REVIEW_REQUIRED,
                    "Fund identity pending",
                    "This asset appears to represent a fund, but its fund identity is not approved for homepage publication.",
                    fundIdentity.sourceName(), fundIdentity.sourceUrl(), fundIdentity.observedAt());
        }
        if (policy != null) {
            return new AssetHomepageContext.FinancialPresentation(
                    AssetHomepageContext.DisplayStatus.fromDatabase(policy.displayStatus()), policy.title(), policy.reason(),
                    policy.source(), policy.sourceUrl(), policy.observedAt() == null ? null : policy.observedAt().toInstant());
        }
        if (metrics.isEmpty()) {
            return new AssetHomepageContext.FinancialPresentation(
                    AssetHomepageContext.DisplayStatus.SOURCE_UNSUPPORTED,
                    "Operating metrics are not mapped from this source",
                    "The current SEC record does not contain confirmed operating facts that can be mapped to the StockTokenDesk financial metric model.",
                    "SEC Company Facts", "https://data.sec.gov/api/xbrl/companyfacts/", null);
        }
        FinancialMetricObservation latest = metrics.getFirst();
        boolean allVerified = allMetricsVerified(metrics);
        return new AssetHomepageContext.FinancialPresentation(
                allVerified ? AssetHomepageContext.DisplayStatus.AVAILABLE : AssetHomepageContext.DisplayStatus.DATA_STALE,
                "Confirmed operating metrics",
                allVerified ? "The page contains confirmed reported or derived observations."
                        : "Some stored financial observations are not current enough for an unqualified display.",
                latest.source(), latest.sourceUrl(), latest.observedAt());
    }

    static AssetHomepageContext.SectionStatus financialMetricsStatus(
            List<FinancialMetricObservation> metrics, AssetHomepageContext.FundIdentityPresentation fundIdentity) {
        if (fundIdentity != null) {
            return fundIdentity.qualityStatus() == SecurityFundIdentity.QualityStatus.VERIFIED
                    ? fundProfileAvailableStatus(fundIdentity)
                    : fundReviewRequiredStatus(fundIdentity);
        }
        if (metrics.isEmpty()) {
            return new AssetHomepageContext.SectionStatus(AssetHomepageContext.Status.UNAVAILABLE,
                    "SEC Company Facts", null, null,
                    "No confirmed financial observations are stored for this token.");
        }
        FinancialMetricObservation latest = metrics.getFirst();
        boolean allVerified = allMetricsVerified(metrics);
        return new AssetHomepageContext.SectionStatus(allVerified ? AssetHomepageContext.Status.VERIFIED : AssetHomepageContext.Status.REVIEW_REQUIRED,
                latest.source(), latest.sourceUrl(), latest.observedAt(),
                allVerified ? "The page contains confirmed reported or derived observations."
                        : "At least one financial observation requires review.");
    }

    static AssetHomepageContext.SectionStatus filingStatus(
            List<FinancialMetricObservation> metrics, AssetHomepageContext.FundIdentityPresentation fundIdentity) {
        if (fundIdentity != null) {
            return fundIdentity.qualityStatus() == SecurityFundIdentity.QualityStatus.VERIFIED
                    ? fundProfileAvailableStatus(fundIdentity)
                    : fundReviewRequiredStatus(fundIdentity);
        }
        if (metrics.isEmpty()) {
            return new AssetHomepageContext.SectionStatus(AssetHomepageContext.Status.UNAVAILABLE,
                    "SEC Company Facts", null, null, "No filing-backed metric has been connected yet.");
        }
        FinancialMetricObservation latest = metrics.getFirst();
        return new AssetHomepageContext.SectionStatus(AssetHomepageContext.Status.VERIFIED,
                latest.source(), latest.sourceUrl(), latest.observedAt(),
                "The latest stored financial observations are linked to filing facts.");
    }

    private static boolean allMetricsVerified(List<FinancialMetricObservation> metrics) {
        for (FinancialMetricObservation metric : metrics) {
            if (metric.qualityStatus() != FinancialMetricObservation.QualityStatus.VERIFIED) {
                return false;
            }
        }
        return true;
    }

    private static AssetHomepageContext.SectionStatus fundProfileAvailableStatus(
            AssetHomepageContext.FundIdentityPresentation fundIdentity) {
        return new AssetHomepageContext.SectionStatus(AssetHomepageContext.Status.AVAILABLE,
                fundIdentity.sourceName(), fundIdentity.sourceUrl(), fundIdentity.observedAt(),
                "This asset is a fund. Company financial statement metrics are not applicable; use the verified fund identity below.");
    }

    private static AssetHomepageContext.SectionStatus fundReviewRequiredStatus(
            AssetHomepageContext.FundIdentityPresentation fundIdentity) {
        return new AssetHomepageContext.SectionStatus(AssetHomepageContext.Status.REVIEW_REQUIRED,
                fundIdentity.sourceName(), fundIdentity.sourceUrl(), fundIdentity.observedAt(),
                "Financial metrics remain hidden until the SEC fund identity is approved for homepage publication.");
    }

    static AssetHomepageContext.DataQualitySummary overallQuality(
            CatalogSearch.Candidate token, AssetHomepageContext.SectionStatus underlyingSecurity,
            AssetHomepageContext.SectionStatus presentation,
            AssetHomepageContext.SectionStatus companyProfile,
            AssetHomepageContext.SectionStatus financialMetrics,
            AssetHomepageContext.FundIdentityPresentation fundIdentity) {
        if (token.mappingStatus() == CatalogSearch.MappingStatus.REVIEW_REQUIRED
                || underlyingSecurity.status() == AssetHomepageContext.Status.REVIEW_REQUIRED
                || underlyingSecurity.status() == AssetHomepageContext.Status.UNAVAILABLE
                || fundIdentity != null && fundIdentity.displayStatus() == AssetHomepageContext.Status.REVIEW_REQUIRED) {
            return new AssetHomepageContext.DataQualitySummary(AssetHomepageContext.Status.REVIEW_REQUIRED,
                    "Token-to-security mapping is not fully approved.");
        }
        if (presentation.status() == AssetHomepageContext.Status.FALLBACK
                || companyProfile.status() == AssetHomepageContext.Status.UNAVAILABLE
                || financialMetrics.status() == AssetHomepageContext.Status.UNAVAILABLE) {
            return new AssetHomepageContext.DataQualitySummary(AssetHomepageContext.Status.FALLBACK,
                    "The token page is available, but some company context is still missing.");
        }
        return new AssetHomepageContext.DataQualitySummary(AssetHomepageContext.Status.VERIFIED,
                "The token page has approved identity and connected company context.");
    }
}
