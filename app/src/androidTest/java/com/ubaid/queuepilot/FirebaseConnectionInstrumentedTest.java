package com.ubaid.queuepilot;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class FirebaseConnectionInstrumentedTest {
    @Test public void configuredFirebaseInstancesAreAvailable() {
        FirebaseManager manager = FirebaseManager.getInstance();
        assertSame(manager, FirebaseManager.getInstance());
        assertNotNull(manager.getAuth());
        assertNotNull(manager.getFirestore());
        String project = manager.getFirebaseApp().getOptions().getProjectId();
        assertNotNull("Missing Firebase project ID", project);
        assertFalse("Missing Firebase project ID", project.trim().isEmpty());
    }

    // Read-only cloud probe. No users or records are created. Run with a signed-out
    // development install on an online device. Do not sign out a real user's session.
    @Test public void cloudRejectsUnauthenticatedPrivateRead() throws Exception {
        FirebaseManager manager = FirebaseManager.getInstance();
        assertNull("Use a signed-out development install for this test", manager.getCurrentUser());
        try {
            Tasks.await(manager.getFirestore().collection("users")
                    .document("queuenova-connection-probe").get(Source.SERVER),
                    45, TimeUnit.SECONDS);
            fail("Unexpected private read allowed; inspect published Firestore rules");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            assertTrue("Expected Firestore permission error, got: " + cause,
                    cause instanceof FirebaseFirestoreException);
            assertEquals("Server must reject unauthorized read",
                    FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    ((FirebaseFirestoreException) cause).getCode());
        }
    }
}
