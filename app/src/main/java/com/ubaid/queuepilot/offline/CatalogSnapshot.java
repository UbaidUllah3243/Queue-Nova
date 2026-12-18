package com.ubaid.queuepilot.offline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class CatalogSnapshot {
    public static final long MAX_AGE_MILLIS = 24L * 60 * 60 * 1000;
    public enum Origin { SERVER, SAVED }
    private final List<CatalogEntry> entries;
    private final Origin origin;
    private final long fetchedAtMillis;

    public CatalogSnapshot(List<CatalogEntry> entries, Origin origin, long fetchedAtMillis) {
        if (entries == null || origin == null || fetchedAtMillis <= 0)
            throw new IllegalArgumentException("Invalid snapshot");
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        this.origin = origin;
        this.fetchedAtMillis = fetchedAtMillis;
    }
    public List<CatalogEntry> getEntries() { return entries; }
    public Origin getOrigin() { return origin; }
    public long getFetchedAtMillis() { return fetchedAtMillis; }
    public static boolean invalidateOn(com.ubaid.queuepilot.repositories.RepositoryError error) {
        if (error == null) return false;
        switch (error) {
            case PERMISSION_DENIED:
            case NOT_AUTHENTICATED:
            case ACCOUNT_UNAVAILABLE:
            case SESSION_CHANGED:
                return true;
            default: return false;
        }
    }

    public boolean isSaved() { return origin == Origin.SAVED; }
    public boolean isExpired(long nowMillis) {
        return nowMillis < fetchedAtMillis || nowMillis - fetchedAtMillis >= MAX_AGE_MILLIS;
    }
}
