package com.ubaid.queuepilot.offline;

import android.content.Context;
import android.util.AtomicFile;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** App-private, no-backup catalog files. One organization list and one selected service list. */
public final class CatalogCache {
    private static final Object LOCK = new Object();
    private static final String ORGANIZATIONS = "nova_organizations_v1.json";
    private static final String SERVICES = "nova_services_v1.json";
    private final Context context;

    public CatalogCache(Context context) { this.context = context.getApplicationContext(); }
    private AtomicFile file(String organizationId) {
        return new AtomicFile(new File(context.getNoBackupFilesDir(),
                organizationId == null ? ORGANIZATIONS : SERVICES));
    }
    private String scope(String organizationId) { return organizationId == null ? "organizations" : "services:" + organizationId; }

    // Call from a worker thread. Cache failure does not invalidate a successful server read.
    public boolean save(String uid, String organizationId, CatalogSnapshot snapshot) {
        if (uid == null || snapshot.getOrigin() != CatalogSnapshot.Origin.SERVER) return false;
        synchronized (LOCK) {
            AtomicFile target = file(organizationId);
            FileOutputStream stream = null;
            try {
                JSONObject obj = new JSONObject();
                obj.put("version", 1);
                obj.put("owner", uid);
                obj.put("scope", scope(organizationId));
                obj.put("fetchedAt", snapshot.getFetchedAtMillis());
                JSONArray rows = new JSONArray();
                for (CatalogEntry entry : snapshot.getEntries()) {
                    JSONObject row = new JSONObject();
                    row.put("id", entry.getId());
                    row.put("name", entry.getName());
                    row.put("price", entry.getPriceMinorUnits() == null ? JSONObject.NULL : entry.getPriceMinorUnits());
                    row.put("currency", entry.getCurrencyCode() == null ? JSONObject.NULL : entry.getCurrencyCode());
                    row.put("duration", entry.getDurationMinutes() == null ? JSONObject.NULL : entry.getDurationMinutes());
                    rows.put(row);
                }
                obj.put("rows", rows);
                stream = target.startWrite();
                stream.write(obj.toString().getBytes(StandardCharsets.UTF_8));
                target.finishWrite(stream);
                return true;
            } catch (Exception e) {
                if (stream != null) target.failWrite(stream);
                return false;
            }
        }
    }

    // Null represents missing, expired, malformed or mismatched cache; not an empty catalog.
    public CatalogSnapshot load(String uid, String organizationId, long nowMillis) {
        if (uid == null) return null;
        synchronized (LOCK) {
            try {
                JSONObject obj = new JSONObject(new String(file(organizationId).readFully(), StandardCharsets.UTF_8));
                if (obj.getInt("version") != 1 || !uid.equals(obj.getString("owner"))
                        || !scope(organizationId).equals(obj.getString("scope"))) return null;
                JSONArray rows = obj.getJSONArray("rows");
                if (rows.length() > 50) return null;
                List<CatalogEntry> entries = new ArrayList<>();
                for (int i = 0; i < rows.length(); i++) {
                    JSONObject row = rows.getJSONObject(i);
                    entries.add(new CatalogEntry(row.getString("id"), row.getString("name"),
                            row.isNull("price") ? null : row.getLong("price"),
                            row.isNull("currency") ? null : row.getString("currency"),
                            row.isNull("duration") ? null : row.getLong("duration")));
                }
                CatalogSnapshot snapshot = new CatalogSnapshot(entries, CatalogSnapshot.Origin.SAVED, obj.getLong("fetchedAt"));
                return snapshot.isExpired(nowMillis) ? null : snapshot;
            } catch (Exception e) { return null; }
        }
    }

    public void clear() {
        synchronized (LOCK) {
            file(null).delete();
            // Any non-null ID selects the single service file.
            file("unused").delete();
        }
    }
}
