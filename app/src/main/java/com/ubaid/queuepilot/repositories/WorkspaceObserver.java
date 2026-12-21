package com.ubaid.queuepilot.repositories;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.lifecycle.*;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import java.util.*;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.offline.ConnectivityMonitor;

/** One set of listeners per visible workspace. Data changes invalidate, never authorize. */
public final class WorkspaceObserver implements DefaultLifecycleObserver, AutoCloseable {
    private final FirebaseManager firebase = FirebaseManager.getInstance();
    private final FirebaseFirestore db = firebase.getFirestore();
    private final List<ListenerRegistration> registrations = new ArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LifecycleOwner lifecycle;
    private final String user, role, org;
    private final Runnable refresh, recheck, badge;
    private final View root;
    private final ConnectivityMonitor connectivity;
    private ConnectivityMonitor.State previous;
    private String service;
    private int epoch;
    private boolean started;
    private final Runnable dispatch = new Runnable() {
        @Override public void run() {
            if (!started || !root.isAttachedToWindow()) return;
            if (!root.hasWindowFocus()) { main.postDelayed(this, 750); return; }
            refresh.run();
        }
    };

    public WorkspaceObserver(LifecycleOwner lifecycle, View root, String role, String org,
                             Runnable refresh, Runnable recheck, Runnable badge) {
        this.lifecycle = lifecycle;
        this.role = role;
        this.org = org;
        this.root = root;
        this.refresh = refresh;
        this.recheck = recheck;
        this.badge = badge;
        user = firebase.getCurrentUserId();
        connectivity = new ConnectivityMonitor(root.getContext(), state -> {
            android.widget.TextView banner = root.findViewById(R.id.dashConnection);
            boolean offline = state == ConnectivityMonitor.State.OFFLINE;
            banner.setVisibility(offline || state == ConnectivityMonitor.State.UNVALIDATED ? View.VISIBLE : View.GONE);
            banner.setText(offline ? "Offline · Displayed records may be out of date" : "Checking connection…");
            if (previous != null && previous != state && (offline || state == ConnectivityMonitor.State.ONLINE)) {
                main.removeCallbacks(dispatch);
                main.postDelayed(dispatch, 450);
            }
            previous = state;
        });
        lifecycle.getLifecycle().addObserver(this);
    }

    public void service(String selected) {
        if (Objects.equals(selected, service)) return;
        service = selected;
        if (started) { stop(); start(); }
    }

    private void guard(DocumentReference ref, boolean profile, boolean membership) {
        int stamp = epoch;
        final Object[] revision = {null};
        registrations.add(ref.addSnapshotListener(MetadataChanges.INCLUDE, (doc, error) -> {
            if (stamp != epoch) return;
            if (doc != null && (doc.getMetadata().isFromCache() || doc.getMetadata().hasPendingWrites())) return;
            boolean denied = error != null || doc == null || !doc.exists()
                    || !user.equals(firebase.getCurrentUserId())
                    || (profile && (!user.equals(doc.get("uid")) || !"ACTIVE".equals(doc.get("accountStatus"))))
                    || (!profile && !Boolean.TRUE.equals(doc.get("isActive")))
                    || ((profile || membership) && !role.equals(doc.get("role")))
                    || (membership && (!user.equals(doc.get("userId")) || !org.equals(doc.get("organizationId"))));
            Object version = denied ? null : doc.get("updatedAt");
            if (denied || (revision[0] != null && !Objects.equals(revision[0], version))) {
                stop();
                recheck.run();
            } else revision[0] = version;
        }));
    }

    private void watch(Query query, boolean inbox) {
        int stamp = epoch;
        final boolean[] first = {true};
        registrations.add(query.limit(1).addSnapshotListener(MetadataChanges.INCLUDE, (rows, error) -> {
            if (stamp != epoch || !user.equals(firebase.getCurrentUserId())) return;
            if (error != null || rows == null || rows.getMetadata().isFromCache()
                    || rows.getMetadata().hasPendingWrites()) return;
            if (first[0]) { first[0] = false; return; }
            if (rows.getDocumentChanges().isEmpty()) return;
            if (inbox) badge.run();
            else {
                main.removeCallbacks(dispatch);
                main.postDelayed(dispatch, 450);
            }
        }));
    }

    private void start() {
        if (started || user == null) return;
        started = true;
        connectivity.start();
        guard(db.document("users/" + user), true, false);
        watch(db.collection("notifications").whereEqualTo("userId", user)
                .orderBy("createdAt", Query.Direction.DESCENDING), true);
        // Customer panels subscribe directly through RecordFeed. Reloading the whole
        // page on the same event would discard pagination and close open dialogs.
        if (org == null) return;
        guard(db.document("organizations/" + org), false, false);
        guard(db.document("organizations/" + org + "/memberships/" + user), false, true);
        boolean staff = "STAFF".equals(role);
        if (staff && service == null) return;
        for (String path : new String[]{"queues", "tokens", "visits", "counters"}) {
            Query query = db.collection(path).whereEqualTo("organizationId", org);
            if (staff) {
                query = query.whereEqualTo("serviceId", service);
                if (!"queues".equals(path)) query = query.whereEqualTo("assignedStaffId", user);
            }
            watch(query.orderBy("updatedAt", Query.Direction.DESCENDING), false);
        }
    }

    @androidx.annotation.VisibleForTesting
    int activeListenerCount() {
        return registrations.size();
    }

    private void stop() {
        epoch++;
        started = false;
        connectivity.close();
        main.removeCallbacks(dispatch);
        for (ListenerRegistration listener : registrations) listener.remove();
        registrations.clear();
    }
    @Override public void onStart(@NonNull LifecycleOwner source) { start(); }
    @Override public void onStop(@NonNull LifecycleOwner source) { stop(); }
    @Override public void onDestroy(@NonNull LifecycleOwner source) { close(); }
    @Override public void close() {
        stop();
        lifecycle.getLifecycle().removeObserver(this);
    }
}
