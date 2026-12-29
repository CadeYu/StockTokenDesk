package dev.stocktokendesk.catalog;

enum SicSector {
    AGRICULTURE_FORESTRY(1, 9, "Agriculture & forestry"),
    MINING(10, 14, "Mining"),
    CONSTRUCTION(15, 17, "Construction"),
    MANUFACTURING(20, 39, "Manufacturing"),
    TRANSPORT_UTILITIES(40, 49, "Transport & utilities"),
    WHOLESALE_TRADE(50, 51, "Wholesale trade"),
    RETAIL_TRADE(52, 59, "Retail trade"),
    FINANCE_REAL_ESTATE(60, 67, "Finance & real estate"),
    SERVICES(70, 89, "Services");

    private static final int DIVISION_PREFIX_LENGTH = 2;

    private final int firstGroup;
    private final int lastGroup;
    private final String label;

    SicSector(int firstGroup, int lastGroup, String label) {
        this.firstGroup = firstGroup;
        this.lastGroup = lastGroup;
        this.label = label;
    }

    static String from(String sic) {
        if (!SecIdentifierFormat.isSic(sic)) return null;
        int group = Integer.parseInt(sic.substring(0, DIVISION_PREFIX_LENGTH));
        for (SicSector sector : values()) {
            if (sector.contains(group)) return sector.label;
        }
        return null;
    }

    private boolean contains(int group) {
        return group >= firstGroup && group <= lastGroup;
    }
}
