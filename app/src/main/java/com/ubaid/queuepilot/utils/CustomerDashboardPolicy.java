package com.ubaid.queuepilot.utils;

import java.math.BigDecimal;
import java.util.Locale;

/** Pure display policy: never infer queue position from a token number. */
public final class CustomerDashboardPolicy {
    private CustomerDashboardPolicy() {}
    public static boolean matches(String query, String... fields) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return true;
        for (String field : fields) if (field != null && field.toLowerCase(Locale.ROOT).contains(needle)) return true;
        return false;
    }
    public static String text(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
    public static boolean offers(String mode, Boolean walk, Boolean book) {
        if ("Join queue".equals(mode)) return Boolean.TRUE.equals(walk);
        if ("Book visit".equals(mode)) return Boolean.TRUE.equals(book);
        return "All".equals(mode) && (Boolean.TRUE.equals(walk) || Boolean.TRUE.equals(book));
    }

    public static String price(Long minorUnits, String currency) {
        if (minorUnits == null || minorUnits < 0 || currency == null || !currency.matches("[A-Z]{3}")) return "Price unavailable";
        // The pilot schema stores PKR paisa (two decimal places).
        if (!"PKR".equals(currency)) return "Price unavailable";
        return currency + " " + BigDecimal.valueOf(minorUnits, 2).stripTrailingZeros().toPlainString();
    }
    public static boolean activeToken(String status) {
        return com.ubaid.queuepilot.domain.Decisions.liveToken(status);
    }
    public static boolean upcoming(String status, long startMs, long nowMs) {
        return "CONFIRMED".equals(status) && startMs >= nowMs;
    }
    public static String name(String name) { return text(name, "Customer"); }
}
