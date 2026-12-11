package com.ubaid.queuepilot.offline;

/** Only customer-facing, non-private catalog fields. Never add account or booking data. */
public final class CatalogEntry {
    private final String id;
    private final String name;
    private final Long priceMinorUnits;
    private final String currencyCode;
    private final Long durationMinutes;

    public CatalogEntry(String id, String name, Long priceMinorUnits,
                        String currencyCode, Long durationMinutes) {
        if (id == null || id.trim().isEmpty() || name == null || name.trim().isEmpty())
            throw new IllegalArgumentException("Catalog ID and name required");
        this.id = id;
        this.name = name;
        this.priceMinorUnits = priceMinorUnits;
        this.currencyCode = currencyCode;
        this.durationMinutes = durationMinutes;
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public Long getPriceMinorUnits() { return priceMinorUnits; }
    public String getCurrencyCode() { return currencyCode; }
    public Long getDurationMinutes() { return durationMinutes; }
}
