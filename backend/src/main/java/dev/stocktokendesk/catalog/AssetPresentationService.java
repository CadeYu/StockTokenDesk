package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class AssetPresentationService {
    private static final String DARK_CONTRAST_MODE = "DARK";
    private static final String FALLBACK_MOTIF = "GENERIC_MARKET";
    private static final String FALLBACK_SOURCE = "StockTokenDesk fallback";
    private static final String FALLBACK_FILING_LABEL = "Latest filing data is not connected";
    private static final List<AssetPresentation.AssetTheme> FALLBACK_THEMES = List.of(
            new AssetPresentation.AssetTheme("generic-blue", "#b8d8ff", "#7dd3fc", "#0b1220",
                    "rgba(15, 27, 46, 0.84)", "rgba(184, 216, 255, 0.23)", "#edf5ff", "#9eb1c8", DARK_CONTRAST_MODE),
            new AssetPresentation.AssetTheme("generic-violet", "#d8b4fe", "#a78bfa", "#160f2d",
                    "rgba(36, 24, 70, 0.84)", "rgba(216, 180, 254, 0.24)", "#f5efff", "#b9a9d1", DARK_CONTRAST_MODE),
            new AssetPresentation.AssetTheme("generic-teal", "#99f6e4", "#2dd4bf", "#071d1c",
                    "rgba(11, 45, 43, 0.84)", "rgba(153, 246, 228, 0.23)", "#e8fffb", "#9bc8c1", DARK_CONTRAST_MODE),
            new AssetPresentation.AssetTheme("generic-amber", "#fde68a", "#fbbf24", "#21180a",
                    "rgba(60, 43, 14, 0.84)", "rgba(253, 230, 138, 0.24)", "#fff9e6", "#d3bd82", DARK_CONTRAST_MODE),
            new AssetPresentation.AssetTheme("generic-rose", "#fecdd3", "#fb7185", "#260f18",
                    "rgba(62, 24, 36, 0.84)", "rgba(254, 205, 211, 0.24)", "#fff1f3", "#d6a8af", DARK_CONTRAST_MODE),
            new AssetPresentation.AssetTheme("generic-slate", "#cbd5e1", "#94a3b8", "#111827",
                    "rgba(31, 41, 55, 0.86)", "rgba(203, 213, 225, 0.22)", "#f8fafc", "#a8b4c5", DARK_CONTRAST_MODE));

    private record Identity(int chainId, String contractAddress) {
        Identity {
            contractAddress = contractAddress.toLowerCase(Locale.ROOT);
        }
    }

    private final CatalogService catalog;
    private final AssetPresentationMapper mapper;
    private final JsonMapper jsonMapper;

    AssetPresentationService(CatalogService catalog, AssetPresentationMapper mapper) {
        this.catalog = catalog;
        this.mapper = mapper;
        this.jsonMapper = JsonMapper.builder().findAndAddModules().build();
    }

    AssetPresentation find(int chainId, String address) throws SQLException {
        CatalogSearch.Result result = catalog.token(chainId, address);
        if (result.status() == CatalogSearch.Status.NO_SNAPSHOT) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog snapshot unavailable");
        }
        if (result.status() == CatalogSearch.Status.NO_MATCH || result.candidates().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown token");
        }
        CatalogSearch.Candidate token = result.candidates().getFirst();
        String normalizedAddress = new Identity(token.chainId(), token.contractAddress()).contractAddress();
        AssetPresentationMapper.Row row = mapper.find(token.chainId(), normalizedAddress);
        return row == null ? fallback(token) : toPresentation(row);
    }

    private AssetPresentation toPresentation(AssetPresentationMapper.Row row) {
        AssetPresentation.AssetTheme theme;
        try {
            theme = jsonMapper.readValue(row.themeJson(), AssetPresentation.AssetTheme.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Invalid stored asset presentation theme", exception);
        }
        return new AssetPresentation(row.chainId(), row.contractAddress(), row.ticker(), row.companyName(), row.exchange(),
                row.sector(), row.summary(), row.motif(), row.logoSrc(), theme, row.filingLabel(),
                Optional.ofNullable(row.observedAt()).map(java.sql.Timestamp::toInstant).orElse(null),
                AssetPresentation.QualityStatus.valueOf(row.qualityStatus()), row.sourceName(), row.sourceUrl(),
                AssetPresentation.ReviewStatus.valueOf(row.reviewStatus()),
                Optional.ofNullable(row.reviewedAt()).map(java.sql.Timestamp::toInstant).orElse(null), row.reviewedBy());
    }

    static AssetPresentation fallback(CatalogSearch.Candidate token) {
        AssetPresentation.AssetTheme theme = fallbackTheme(token);
        return new AssetPresentation(token.chainId(), token.contractAddress(), token.ticker(),
                "Underlying company context unavailable", "Exchange unavailable", "Asset context pending",
                "This market page is showing verified token identity while company context is being reviewed.",
                FALLBACK_MOTIF, null, theme, FALLBACK_FILING_LABEL, null,
                AssetPresentation.QualityStatus.FALLBACK, FALLBACK_SOURCE, null,
                AssetPresentation.ReviewStatus.RETIRED, null, null);
    }

    private static AssetPresentation.AssetTheme fallbackTheme(CatalogSearch.Candidate token) {
        String identity = token.chainId() + ":" + token.contractAddress().toLowerCase(Locale.ROOT);
        byte[] digest;
        try {
            digest = MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
        int index = Byte.toUnsignedInt(digest[0]) % FALLBACK_THEMES.size();
        return FALLBACK_THEMES.get(index);
    }
}
