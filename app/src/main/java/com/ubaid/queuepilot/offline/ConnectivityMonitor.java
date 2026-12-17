package com.ubaid.queuepilot.offline;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

/** Use from the main thread. Register in onStart and close in onStop. */
public final class ConnectivityMonitor implements AutoCloseable {
    public enum State { ONLINE, OFFLINE, UNVALIDATED, UNKNOWN }
    public interface Listener { void onChanged(State state); }
    private final ConnectivityManager manager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private boolean started;
    private boolean registered;
    private State last;
    private final ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network network) { changed(); }
        @Override public void onLost(Network network) { changed(); }
        @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) { changed(); }
    };

    private final Runnable settle = this::emit;
    private void changed() {
        main.post(() -> {
            if (!started) return;
            emit();
            // A callback can race the platform update to getActiveNetwork during a
            // transport handover. Coalesce one recheck after the current burst.
            main.removeCallbacks(settle);
            main.postDelayed(settle, 650);
        });
    }

    public ConnectivityMonitor(Context context, Listener listener) {
        manager = (ConnectivityManager) context.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        this.listener = listener;
    }
    public static State current(Context context) {
        return inspect((ConnectivityManager) context.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE));
    }
    private static State inspect(ConnectivityManager manager) {
        if (manager == null) return State.UNKNOWN;
        try {
            Network network = manager.getActiveNetwork();
            if (network == null) return State.OFFLINE;
            NetworkCapabilities caps = manager.getNetworkCapabilities(network);
            if (caps == null) return State.UNKNOWN;
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    ? State.ONLINE : State.UNVALIDATED;
        } catch (SecurityException e) { return State.UNKNOWN; }
    }
    public void start() {
        if (started) return;
        started = true;
        last = null;
        if (manager != null) {
            try { manager.registerDefaultNetworkCallback(callback); registered = true; }
            catch (RuntimeException e) { registered = false; }
        }
        emit();
    }
    private void emit() {
        if (!started) return;
        State next = inspect(manager);
        if (next != last) { last = next; listener.onChanged(next); }
    }
    @Override public void close() {
        started = false;
        main.removeCallbacks(settle);
        if (registered) {
            try { manager.unregisterNetworkCallback(callback); }
            catch (IllegalArgumentException ignored) { }
            registered = false;
        }
    }
}
