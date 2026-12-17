package com.ubaid.queuepilot;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.repositories.AuthRepository;
import org.junit.Test;

import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

public class LocalSessionTest {
    @Test public void demoSignInAndServerProfile() throws Exception {
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        FirebaseManager manager = FirebaseManager.getInstance();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        try {
            assertTrue(Tasks.await(auth.signIn("c1@example.test","Local-only-42!"),30,TimeUnit.SECONDS).isSuccess());
            assertEquals("c1", manager.getCurrentUserId());
            assertTrue(manager.isEmailVerified());
            assertEquals("CUSTOMER",Tasks.await(manager.getFirestore().document("users/c1")
                    .get(Source.SERVER),30,TimeUnit.SECONDS).getString("role"));
        } finally {
            auth.signOut();
        }
    }
}
