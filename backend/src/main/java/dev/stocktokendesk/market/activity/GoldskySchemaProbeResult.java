package dev.stocktokendesk.market.activity;

import java.time.Instant;
import java.util.List;

public record GoldskySchemaProbeResult(String endpoint, List<String> queryRootFields, List<Type> types,
                                       Meta meta, String metaError) {
    public GoldskySchemaProbeResult {
        if (endpoint == null || endpoint.isBlank()) {
            throw new IllegalArgumentException("endpoint must not be blank");
        }
        queryRootFields = List.copyOf(queryRootFields);
        types = List.copyOf(types);
        if (metaError != null && metaError.isBlank()) {
            throw new IllegalArgumentException("metaError must be null or non-blank");
        }
    }

    public record Type(String name, String kind, List<String> fields) {
        public Type {
            if (name == null || name.isBlank() || kind == null || kind.isBlank()) {
                throw new IllegalArgumentException("type name and kind must not be blank");
            }
            fields = List.copyOf(fields);
        }
    }

    public record Meta(Long blockNumber, Instant blockTimestamp, String blockHash, String deployment) {}
}
