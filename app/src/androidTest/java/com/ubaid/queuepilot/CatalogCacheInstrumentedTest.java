package com.ubaid.queuepilot;

import android.content.Context;
import android.content.ContextWrapper;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ubaid.queuepilot.offline.CatalogCache;
import com.ubaid.queuepilot.offline.CatalogEntry;
import com.ubaid.queuepilot.offline.CatalogSnapshot;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.util.Collections;
import java.util.UUID;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CatalogCacheInstrumentedTest {
    private File directory;
    private Context isolated;
    private CatalogCache cache;
    private final long now = 1700000000000L;
    private CatalogSnapshot snapshot;

    @Before public void setUp() {
        Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        directory = new File(target.getCacheDir(), "catalog-test-" + UUID.randomUUID());
        assertTrue(directory.mkdirs());
        // Isolate every test from the app's actual catalog and account data.
        isolated = new ContextWrapper(target) {
            @Override public Context getApplicationContext() { return this; }
            @Override public File getNoBackupFilesDir() { return directory; }
        };
        cache = new CatalogCache(isolated);
        snapshot = new CatalogSnapshot(Collections.singletonList(
                new CatalogEntry("test-service", "Fictional Oil Change", 250000L, "PKR", 30L)),
                CatalogSnapshot.Origin.SERVER, now);
    }

    @After public void tearDown() {
        if (cache != null) cache.clear();
        if (directory != null) directory.delete();
    }

    @Test public void savedCatalogSurvivesNewCacheInstance() {
        assertTrue(cache.save("alice", "orgA", snapshot));
        CatalogSnapshot saved = new CatalogCache(isolated).load("alice", "orgA", now + 1000);
        assertNotNull(saved);
        assertTrue(saved.isSaved());
        assertEquals(now, saved.getFetchedAtMillis());
        assertEquals("test-service", saved.getEntries().get(0).getId());
        assertEquals(Long.valueOf(250000L), saved.getEntries().get(0).getPriceMinorUnits());
    }

    @Test public void accountAndOrganizationIsolation() {
        assertTrue(cache.save("alice", "orgA", snapshot));
        assertNull(cache.load("bob", "orgA", now));
        assertNull(cache.load("alice", "orgB", now));
        assertNull(cache.load(null, "orgA", now));
        assertNotNull(cache.load("alice", "orgA", now));
    }

    @Test public void expiredAndFutureSnapshotsAreRejected() {
        assertTrue(cache.save("alice", "orgA", snapshot));
        assertNotNull(cache.load("alice", "orgA", now + CatalogSnapshot.MAX_AGE_MILLIS - 1));
        assertNull(cache.load("alice", "orgA", now + CatalogSnapshot.MAX_AGE_MILLIS));
        assertNull(cache.load("alice", "orgA", now - 1));
    }

    @Test public void clearRemovesBothCatalogs() {
        assertTrue(cache.save("alice", null, snapshot));
        assertTrue(cache.save("alice", "orgA", snapshot));
        cache.clear();
        assertNull(cache.load("alice", null, now));
        assertNull(cache.load("alice", "orgA", now));
    }
}
