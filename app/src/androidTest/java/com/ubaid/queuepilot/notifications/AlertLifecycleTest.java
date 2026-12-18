package com.ubaid.queuepilot.notifications;

import android.app.NotificationManager;
import android.content.Context;
import android.service.notification.StatusBarNotification;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ubaid.queuepilot.FirebaseConnectionInstrumentedTest;
import com.ubaid.queuepilot.WorkspaceTest;
import com.ubaid.queuepilot.repositories.AuthRepository;
import com.ubaid.queuepilot.repositories.NotificationRepository;
import com.google.android.gms.tasks.Tasks;

import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class AlertLifecycleTest {
    private StatusBarNotification update(Context context) {
        for (StatusBarNotification entry : context.getSystemService(NotificationManager.class).getActiveNotifications())
            if (entry.getId() == 7441) return entry;
        return null;
    }

    @Test public void alertFollowsOptInAndVerifiedCustomer() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("com.ubaid.queuepilot.local", app.getPackageName());
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        boolean handoff = false;
        try {
            WorkspaceTest.signInDemo(auth, "c1");
            assertFalse(NovaAlerts.enabled(app, "c1"));
            NovaAlerts.notifyUpdate(app, "c1");
            assertNull(update(app));
            NovaAlerts.enable(app, "c1");
            assertTrue(NovaAlerts.enabled(app, "c1"));
            assertFalse(NovaAlerts.enabled(app, "c2"));
            NovaAlerts.notifyUpdate(app, "c1");
            if (NovaAlerts.allowed(app)) {
                for (int i = 0; i < 50 && update(app) == null; i++) Thread.sleep(100);
                assertNotNull(update(app));
                assertNotNull(update(app).getNotification().contentIntent);
                if ("yes".equals(InstrumentationRegistry.getArguments().getString("leaveAlert"))) {
                    // Explicit AVD-only handoff to a cold system-tray tap. Run normally afterwards.
                    assertEquals("sdk_gphone16k_x86_64", android.os.Build.MODEL);
                    handoff = true;
                    return;
                }
            } else assertNull(update(app));
            NovaAlerts.disable(app);
            assertFalse(Tasks.await(new NotificationRepository().listMyNotifications(),
                    15, TimeUnit.SECONDS).getData().isEmpty());
            NovaAlerts.enable(app, "c1");
            NovaAlerts.notifyUpdate(app, "c1");
            auth.signOut();
            for (int i = 0; i < 50 && update(app) != null; i++) Thread.sleep(100);
            assertNull(update(app));
            assertFalse(NovaAlerts.enabled(app, "c1"));
            assertTrue(NovaAlerts.entries(app, "c1").isEmpty());
            WorkspaceTest.signInDemo(auth, "s1");
            assertFalse(NovaAlerts.enabled(app, "s1"));
            assertNull(update(app));
        } finally {
            if (!handoff) auth.signOut();
        }
    }
}
