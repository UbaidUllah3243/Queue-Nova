package com.ubaid.queuepilot;

import com.ubaid.queuepilot.offline.CatalogEntry;
import com.ubaid.queuepilot.offline.CatalogSnapshot;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import static org.junit.Assert.*;

public class CatalogSnapshotTest {
    private final long fetched = 100000L;
    private CatalogSnapshot saved() {
        return new CatalogSnapshot(Collections.emptyList(), CatalogSnapshot.Origin.SAVED, fetched);
    }
    @Test public void savedSourceIsExplicit() { assertTrue(saved().isSaved()); }
    @Test public void validBeforeExpiry() { assertFalse(saved().isExpired(fetched + CatalogSnapshot.MAX_AGE_MILLIS - 1)); }
    @Test public void expiresAtBoundary() { assertTrue(saved().isExpired(fetched + CatalogSnapshot.MAX_AGE_MILLIS)); }
    @Test public void rejectsClockRollback() { assertTrue(saved().isExpired(fetched - 1)); }
    @Test public void defensivelyCopiesEntries() {
        ArrayList<CatalogEntry> list = new ArrayList<>();
        list.add(new CatalogEntry("id", "Oil Change", 250000L, "PKR", 30L));
        CatalogSnapshot snapshot = new CatalogSnapshot(list, CatalogSnapshot.Origin.SERVER, fetched);
        list.clear();
        assertEquals(1, snapshot.getEntries().size());
        assertFalse(snapshot.isSaved());
    }
    @Test(expected = UnsupportedOperationException.class) public void entriesAreReadOnly() {
        saved().getEntries().add(new CatalogEntry("id", "Service", null, null, null));
    }
}
