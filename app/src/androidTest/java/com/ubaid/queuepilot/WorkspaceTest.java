package com.ubaid.queuepilot;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.ubaid.queuepilot.repositories.AuthRepository;
import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

/** Exercises the real launcher, session restoration, scoped tabs and nested navigation. */
public class WorkspaceTest {
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();
    private final Context app = runner.getTargetContext();
    private ActivityScenario<MainActivity> scenario;

    private void await(String title) throws Exception {
        AtomicReference<String> actual = new AtomicReference<>("");
        for (int i = 0; i < 120; i++) {
            scenario.onActivity(activity -> {
                TextView view = activity.findViewById(R.id.dashTitle);
                if (view != null && view.isShown()) actual.set(view.getText().toString());
            });
            if (actual.get().startsWith(title)) return;
            Thread.sleep(120);
        }
        fail("Expected " + title + ", found " + actual.get());
    }

    private View findLabel(View root, String text) {
        if (root instanceof TextView && text.contentEquals(((TextView) root).getText())) return root;
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = findLabel(group.getChildAt(i), text);
                if (match != null) return match;
            }
        }
        return null;
    }

    private void awaitText(String text) throws Exception {
        java.util.concurrent.atomic.AtomicBoolean matched = new java.util.concurrent.atomic.AtomicBoolean();
        for (int i = 0; i < 100; i++) {
            scenario.onActivity(activity -> matched.set(findLabel(activity.findViewById(R.id.dashContent), text) != null));
            if (matched.get()) return;
            Thread.sleep(180);
        }
        fail("Missing label " + text);
    }

    private void label(String text) throws Exception {
        awaitText(text);
        scenario.onActivity(activity -> {
            View v = findLabel(activity.findViewById(R.id.dashContent), text);
            while (v != null && !v.isClickable() && v.getParent() instanceof View) v = (View) v.getParent();
            assertNotNull(v);
            assertTrue(text, v.performClick());
        });
    }

    private void checkIntelligence() throws Exception {
        await("Nova");
        assertFalse(com.ubaid.queuepilot.views.NovaIntelligence.STATUS.available());
        scenario.onActivity(activity -> {
            TextView state = activity.findViewById(R.id.intelligenceState);
            assertEquals(app.getString(R.string.intelligence_status), state.getText().toString());
            assertTrue(androidx.core.view.ViewCompat.isAccessibilityHeading(state));
            View input = activity.findViewById(R.id.intelligenceInput);
            assertFalse(input.isEnabled());
            assertFalse(input.onCheckIsTextEditor());
            assertFalse(activity.findViewById(R.id.intelligenceSend).isEnabled());
        });
    }

    private void checkWorkspace() {
        scenario.onActivity(activity -> {
            int min = Math.round(48 * activity.getResources().getDisplayMetrics().density);
            for (int id : new int[]{R.id.dashProfile, R.id.dashRefresh, R.id.dashNotifications, R.id.dashBack}) {
                View target = activity.findViewById(id);
                if (!target.isShown()) continue;
                assertNotNull(target.getContentDescription());
                assertTrue("Toolbar touch area " + id, target.getWidth() >= min && target.getHeight() >= min);
            }
            assertTrue(androidx.core.view.ViewCompat.isAccessibilityHeading(activity.findViewById(R.id.dashTitle)));
            View scroll = activity.findViewById(R.id.dashScroll);
            if (!com.ubaid.queuepilot.views.AtelierMotion.enabled(scroll)) {
                assertEquals(1f, scroll.getAlpha(), 0f);
                assertEquals(0f, scroll.getTranslationY(), 0f);
            }
        });
    }

    private void tap(int id) {
        scenario.onActivity(activity -> {
            View view = activity.findViewById(id);
            assertTrue("Missing or hidden control " + id, view != null && view.isShown());
            view.performClick();
        });
    }

    private void capture(String name) throws Exception {
        if (!"yes".equals(InstrumentationRegistry.getArguments().getString("evidence"))) return;
        Thread.sleep(800);
        runner.waitForIdleSync();
        Bitmap bitmap = runner.getUiAutomation().takeScreenshot();
        assertNotNull(bitmap);
        File path = new File(app.getExternalFilesDir(null), name + ".png");
        try (FileOutputStream output = new FileOutputStream(path)) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
        } finally { bitmap.recycle(); }
    }

    @Test public void entry() throws Exception {
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        try (ActivityScenario<MainActivity> session = ActivityScenario.launch(MainActivity.class)) {
            scenario = session;
            Thread.sleep(2400);
            capture("entry-welcome");
            tap(R.id.btnSignIn);
            runner.waitForIdleSync();
            capture("entry-roles");
            tap(R.id.roleCustomer);
            capture("entry-login");
            tap(R.id.btnPrimary);
            session.onActivity(activity -> assertNotNull(((com.google.android.material.textfield.TextInputLayout)
                    activity.findViewById(R.id.emailLayout)).getError()));
            tap(R.id.btnForgot);
            capture("entry-recover");
            tap(R.id.btnSecondary);
            tap(R.id.btnSecondary);
            capture("entry-signup");
            session.onActivity(activity -> {
                assertTrue(activity.findViewById(R.id.etConfirm).isShown());
                assertFalse(activity.findViewById(R.id.roleAdmin).isShown());
                assertFalse(activity.findViewById(R.id.etPassword).isSaveEnabled());
            });
        }
    }

    private void workspace(String user, String home, int[] ids, String[] pages) throws Exception {
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        android.content.SharedPreferences appearance = app.getSharedPreferences("nova_appearance", 0);
        int previous = appearance.getInt("mode", 2);
        boolean light = "yes".equals(InstrumentationRegistry.getArguments().getString("platinum"));
        assertTrue(appearance.edit().putInt("mode", light ? 1 : 2).commit());
        assertTrue(Tasks.await(auth.signIn(user + "@example.test", "Local-only-42!"), 30, TimeUnit.SECONDS).isSuccess());
        app.getSharedPreferences("queuenova_session", 0).edit().putString("org_" + user, "A").apply();
        try (ActivityScenario<MainActivity> session = ActivityScenario.launch(MainActivity.class)) {
            scenario = session;
            await(home);
            Thread.sleep(2200);
            checkWorkspace();
            capture(user + "-home");
            for (int i = 0; i < ids.length; i++) {
                int tab = ids[i];
                tap(tab);
                await(pages[i]);
                session.onActivity(activity -> {
                    BottomNavigationView nav = activity.findViewById(R.id.dashNav);
                    assertEquals(ids.length + 1, nav.getMenu().size());
                    assertEquals(tab, nav.getSelectedItemId());
                });
                if (tab == R.id.dash_ai) checkIntelligence();
                if (tab == R.id.admin_analytics) awaitText("Save CSV");
                capture(user + "-" + app.getResources().getResourceEntryName(tab));
                if (tab == R.id.dash_services) {
                    label("View services");
                    await("Services");
                    capture(user + "-services");
                    tap(R.id.dashBack);
                    await("Service centers");
                }
                if (tab == R.id.admin_operations) {
                    for (String[] route : new String[][]{{"Appointments","visits"},{"Activity log","audit"},
                            {"Customer feedback","feedback"},{"Service history","history"}}) {
                        label(route[0]);
                        await(route[0]);
                        capture(user + "-" + route[1]);
                        tap(R.id.dashBack);
                        await("Operations");
                    }
                    label("Center details");
                    capture(user + "-center");
                    androidx.test.espresso.Espresso.pressBack();
                    await("Operations");
                }
                if (tab == R.id.admin_more) {
                    onView(withText("Team management")).perform(click());
                    await("Team");
                    capture("admina-team");
                    onView(withText("Link staff")).perform(click());
                    onView(withText("Review")).perform(click());
                    onView(withText("Cancel")).perform(click());
                    tap(R.id.dashBack);
                    await("Manage");
                    onView(withText("Service bays")).perform(click());
                    await("Service bays");
                    capture("admina-bays");
                    tap(R.id.dashBack);
                    await("Manage");
                    onView(withText("Service catalog")).perform(click());
                    await("Service catalog");
                    capture("admina-services");
                    tap(R.id.dashBack);
                    await("Manage");
                }
                if (tab == R.id.staff_scan) {
                    onView(withText("Scan or enter code")).perform(click());
                    onView(withText("Appointment")).perform(click());
                    onView(withText("Enter pass code manually")).perform(click());
                    onView(withText("Verify")).perform(click());
                    onView(withText("Enter pass code")).check(androidx.test.espresso.assertion.ViewAssertions
                            .matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
                    onView(withText("Cancel")).perform(click());
                }
            }
            if (!"c1".equals(user)) {
                tap(R.id.dashAi);
                checkIntelligence();
                capture(user + "-ai");
                androidx.test.espresso.Espresso.pressBack();
                await(pages[pages.length - 1]);
            }
            tap(R.id.dashProfile);
            await("My account");
            checkWorkspace();
            capture(user + "-account");
            label("Help and support");
            capture(user + "-help");
            onView(withText("Done")).perform(click());
            label("Appearance");
            capture(user + "-appearance");
            onView(withText("Cancel")).perform(click());
            tap(R.id.dashNotifications);
            await("Notifications");
            capture(user + "-notifications");
            if ("c1".equals(user)) {
                awaitText("View record");
                session.onActivity(activity -> {
                    View record = findLabel(activity.findViewById(R.id.dashContent), "View record");
                    assertNotNull(record);
                    record.performClick();
                });
                runner.waitForIdleSync();
                Thread.sleep(1300);
                onView(withText("Close")).perform(click());
            }
            session.recreate();
            await("Notifications");
            tap(R.id.dashBack);
            await("My account");
            tap(R.id.dashBack);
            await(pages[pages.length - 1]);
        } finally {
            assertTrue(appearance.edit().putInt("mode", previous).commit());
            auth.signOut();
            app.getSharedPreferences("queuenova_session", 0).edit().remove("org_" + user).apply();
        }
    }

    @Test public void customer() throws Exception {
        workspace("c1", "Hello", new int[]{R.id.dash_services,R.id.dash_ai,R.id.dash_bookings,R.id.dash_garage},
                new String[]{"Service centers","Nova","Visits","My garage"});
    }

    @Test public void staff() throws Exception {
        workspace("s1", "Service floor", new int[]{R.id.staff_queues,R.id.staff_scan,R.id.staff_visits,R.id.staff_bays},
                new String[]{"Service queues","Scan pass","Appointments","Service bays"});
    }

    @Test public void administrator() throws Exception {
        workspace("admina", "Center overview", new int[]{R.id.admin_operations,R.id.admin_analytics,R.id.admin_more},
                new String[]{"Operations","Insights","Manage"});
    }
}
