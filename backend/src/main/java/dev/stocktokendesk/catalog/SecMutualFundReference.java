package dev.stocktokendesk.catalog;

public record SecMutualFundReference(
        String registrantCik,
        String seriesId,
        String classId,
        String ticker) {
}
