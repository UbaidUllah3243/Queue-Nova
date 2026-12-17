package com.ubaid.queuepilot;

import android.app.Application;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.viewmodels.AuthViewModel;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import static org.junit.Assert.*;

public class IdentityTest {
    private final AuthRepository auth = new AuthRepository();
    private final UserRepository users = new UserRepository();

    @Before public void setup() {
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        auth.signOut();
    }

    @After public void stop() { auth.signOut(); }

    private <T> RepositoryResult<T> result(Task<RepositoryResult<T>> task) throws Exception {
        return Tasks.await(task, 25, TimeUnit.SECONDS);
    }

    @Test public void registrationRecoveryAndDuplicates() throws Exception {
        String address = "customer-" + UUID.randomUUID() + "@example.test";
        String secret = "Example!" + UUID.randomUUID() + "9";
        assertFalse(result(auth.register(address, "short")).isSuccess());
        assertTrue(result(auth.register(address, secret)).isSuccess());
        assertTrue(result(auth.sendVerificationEmail()).isSuccess());
        assertEquals(Boolean.FALSE, result(auth.refreshVerification()).getData());
        assertFalse(result(users.initializeCustomerProfile("Test driver", "")).isSuccess());
        auth.signOut();
        assertFalse(result(auth.register(address, secret)).isSuccess());
        assertFalse(result(auth.signIn(address, "invalid")).isSuccess());
        assertTrue(result(auth.sendPasswordReset(address)).isSuccess());
        assertNull(auth.getCurrentUser());
    }

    @Test public void wrongRoleSignsOut() throws Exception {
        android.app.Instrumentation runner = InstrumentationRegistry.getInstrumentation();
        AuthViewModel model = new AuthViewModel((Application) runner.getTargetContext().getApplicationContext());
        runner.runOnMainSync(() -> {
            model.initialize(false);
            model.chooseRole("ADMIN");
            model.submit("c1@example.test", "Local-only-42!", "");
        });
        java.util.concurrent.atomic.AtomicBoolean rejected = new java.util.concurrent.atomic.AtomicBoolean();
        for (int i = 0; i < 100 && !rejected.get(); i++) {
            Thread.sleep(150);
            runner.runOnMainSync(() -> rejected.set(model.current().error
                    && model.current().mode == AuthViewModel.Mode.LOGIN
                    && model.current().message.contains("not authorized")));
        }
        assertTrue(rejected.get());
        assertNull(auth.getCurrentUser());
    }

    @Test public void editProfileKeepsRole() throws Exception {
        assertTrue(result(auth.signIn("c2@example.test", "Local-only-42!")).isSuccess());
        String original = result(users.getMyProfile()).getData().getFullName();
        try {
            assertFalse(result(users.updateMyProfile("", "")).isSuccess());
            assertTrue(result(users.updateMyProfile("Test customer", "")).isSuccess());
            assertEquals("Test customer", result(users.getMyProfile()).getData().getFullName());
            assertEquals("CUSTOMER", result(users.getMyProfile()).getData().getRole());
        } finally {
            assertTrue(result(users.updateMyProfile(original, "")).isSuccess());
        }
    }
}
