package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.http.HttpScheme;
import java.net.URI;
import org.springframework.core.env.Environment;
import org.springframework.web.reactive.function.client.WebClient;

final class AccountEligibilityConfiguration {
    static final String ELIGIBILITY_URL_PROPERTY = "MAINNET_ELIGIBILITY_URL";
    static final String EMPTY_VALUE = "";

    private AccountEligibilityConfiguration() {
    }

    static AccountEligibility configured(Environment environment, WebClient.Builder builder) {
        URI endpoint;
        try {
            endpoint = URI.create(environment.getProperty(ELIGIBILITY_URL_PROPERTY, EMPTY_VALUE));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
        if (!HttpScheme.HTTPS.matches(endpoint) || endpoint.getHost() == null || endpoint.getUserInfo() != null
                || endpoint.getFragment() != null) {
            return null;
        }
        return remote(endpoint, builder);
    }

    static AccountEligibility remote(URI endpoint, WebClient.Builder builder) {
        return new RemoteAccountEligibility(endpoint, builder);
    }
}
