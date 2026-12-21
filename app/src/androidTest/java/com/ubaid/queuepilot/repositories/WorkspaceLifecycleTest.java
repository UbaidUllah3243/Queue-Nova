package com.ubaid.queuepilot.repositories;

import android.app.Instrumentation;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ubaid.queuepilot.FirebaseConnectionInstrumentedTest;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.WorkspaceTest;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class WorkspaceLifecycleTest {
    private static final class Screen implements LifecycleOwner {
        final LifecycleRegistry lifecycle = new LifecycleRegistry(this);
        @NonNull @Override public Lifecycle getLifecycle() { return lifecycle; }
    }

    @Test public void listenersFollowScopeAndStopWithTheScreen() throws Exception {
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        try {
            check(auth, "c1", "CUSTOMER", null, 2);
            check(auth, "s1", "STAFF", "A", 4);
            check(auth, "admina", "ADMIN", "A", 8);
        } finally {
            auth.signOut();
        }
    }

    private void check(AuthRepository auth, String user, String role, String org, int initial) throws Exception {
        auth.signOut();
        WorkspaceTest.signInDemo(auth, user);
        Instrumentation runner = InstrumentationRegistry.getInstrumentation();
        runner.runOnMainSync(() -> {
            Screen screen = new Screen();
            TextView banner = new TextView(runner.getTargetContext());
            banner.setId(R.id.dashConnection);
            // Use real registrations. The profile and inbox are always watched.
            // Operators also guard center and membership. Only scoped operators
            // subscribe to the four collections of operational changes.
            try (WorkspaceObserver observer = new WorkspaceObserver(screen, banner, role,
                    org, () -> {}, () -> {}, () -> {})) {
                for (int i = 0; i < 20; i++) {
                    screen.lifecycle.setCurrentState(Lifecycle.State.STARTED);
                    assertEquals(role, initial, observer.activeListenerCount());
                    if ("STAFF".equals(role)) {
                        observer.service("wash");
                        observer.service("wash");
                        assertEquals(8, observer.activeListenerCount());
                        observer.service(null);
                        assertEquals(4, observer.activeListenerCount());
                    }
                    screen.lifecycle.setCurrentState(Lifecycle.State.CREATED);
                    assertEquals(0, observer.activeListenerCount());
                }
                screen.lifecycle.setCurrentState(Lifecycle.State.STARTED);
                screen.lifecycle.setCurrentState(Lifecycle.State.DESTROYED);
                assertEquals(0, observer.activeListenerCount());
            }
        });
    }
}
