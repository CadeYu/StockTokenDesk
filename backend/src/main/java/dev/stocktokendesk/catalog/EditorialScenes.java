package dev.stocktokendesk.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;

final class EditorialScenes {
    private static final Properties ASSETS = load();

    private EditorialScenes() {}

    static String forToken(CatalogSearch.Candidate token) {
        if (token.mappingStatus() != CatalogSearch.MappingStatus.VERIFIED) return null;
        String key = token.chainId() + "." + token.contractAddress().toLowerCase(Locale.ROOT);
        String ticker = ASSETS.getProperty(key);
        return ticker != null && ticker.equals(token.ticker())
                ? "/assets/scenes/" + ticker.toLowerCase(Locale.ROOT) + ".svg" : null;
    }

    private static Properties load() {
        Properties assets = new Properties();
        try (InputStream input = Objects.requireNonNull(EditorialScenes.class.getResourceAsStream("/asset-scenes.properties"))) {
            assets.load(input);
            return assets;
        } catch (IOException error) {
            throw new UncheckedIOException(CatalogMessages.EDITORIAL_SCENE_REGISTRY_READ_FAILED, error);
        }
    }
}
