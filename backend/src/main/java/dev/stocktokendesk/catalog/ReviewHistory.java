package dev.stocktokendesk.catalog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ReviewHistory<E> {
    private record AssetKey(int chainId, String address) {}

    private final Map<AssetKey, List<E>> events = new HashMap<>();

    void add(int chainId, String address, E event) {
        events.computeIfAbsent(new AssetKey(chainId, address), ignored -> new ArrayList<>()).add(event);
    }

    List<E> forAsset(int chainId, String address) {
        return events.getOrDefault(new AssetKey(chainId, address), List.of());
    }
}
