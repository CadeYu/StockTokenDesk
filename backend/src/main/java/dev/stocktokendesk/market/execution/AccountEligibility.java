package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.market.rpc.MarketRpc;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@FunctionalInterface
interface AccountEligibility {
    void require(String account, long deadline) throws IOException;

    static AccountEligibility configured(Environment env) {
        URI uri;
        try {
            uri = URI.create(env.getProperty("MAINNET_ELIGIBILITY_URL", ""));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getFragment() != null) return null;
        return remote(uri);
    }

    static AccountEligibility remote(URI uri) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        return (account, deadline) -> {
            var payload = MarketRpc.JSON.createObjectNode().put("chainId", MAINNET_ID).put("account", account);
            var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).header("Content-Type", "application/json")
                    .header("Cache-Control", "no-store").POST(HttpRequest.BodyPublishers.ofString(payload.toString())).build();
            var pending = client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
            try {
                var response = pending.get(5, TimeUnit.SECONDS);
                if (response.statusCode() != 200) throw new IOException("Eligibility service unavailable");
                validate(MarketRpc.JSON.readTree(response.body()), account, deadline);
            } catch (InterruptedException interrupted) {
                pending.cancel(true);
                Thread.currentThread().interrupt();
                throw new IOException("Eligibility request interrupted", interrupted);
            } catch (ExecutionException | TimeoutException failure) {
                pending.cancel(true);
                throw new IOException("Eligibility request failed", failure);
            }
        };
    }

    static void validate(JsonNode decision, String account, long deadline) throws IOException {
        if (decision == null || !account.equalsIgnoreCase(decision.path("account").textValue())
                || !decision.path("chainId").isIntegralNumber() || !decision.path("chainId").canConvertToInt()
                || decision.path("chainId").intValue() != MAINNET_ID || !decision.path("eligible").isBoolean()
                || !decision.path("expiresAt").isIntegralNumber() || !decision.path("expiresAt").canConvertToLong()) {
            throw new IOException("Invalid eligibility response");
        }
        if (!decision.get("eligible").booleanValue()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is ineligible");
        }
        if (decision.get("expiresAt").longValue() < deadline) throw new IOException("Eligibility does not cover plan deadline");
    }
}
