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

    private int originalMode;

    @org.junit.Before public void configureAppearance() {
        android.content.SharedPreferences settings = app.getSharedPreferences("nova_appearance", 0);
        originalMode = settings.getInt("mode", 2);
        String light = InstrumentationRegistry.getArguments().getString("platinum");
        if (light != null) assertTrue(settings.edit().putInt("mode", "yes".equals(light) ? 1 : 2).commit());
    }

    @org.junit.After public void restoreAppearance() {
        assertTrue(app.getSharedPreferences("nova_appearance", 0).edit().putInt("mode", originalMode).commit());
    }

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

    private void radio(String operation) throws Exception {
        android.os.ParcelFileDescriptor descriptor = runner.getUiAutomation()
                .executeShellCommand("cmd connectivity airplane-mode " + operation);
        try (java.io.InputStream in = new android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            while (in.read() != -1) { /* wait for shell completion */ }
        }
    }

    /** Optional, explicit emulator-only check. Never touch physical or host radios. */
    private void savedServices() throws Exception {
        if (!"yes".equals(InstrumentationRegistry.getArguments().getString("catalogOffline"))) return;
        assertEquals("com.ubaid.queuepilot.local", app.getPackageName());
        assertEquals("sdk_gphone16k_x86_64", android.os.Build.MODEL);
        assertEquals(0, android.provider.Settings.Global.getInt(app.getContentResolver(),
                android.provider.Settings.Global.AIRPLANE_MODE_ON, -1));
        awaitText("Wash A");
        try {
            radio("enable");
            for (int i = 0; i < 60 && com.ubaid.queuepilot.offline.ConnectivityMonitor.current(app)
                    != com.ubaid.queuepilot.offline.ConnectivityMonitor.State.OFFLINE; i++) Thread.sleep(150);
            assertEquals(1, android.provider.Settings.Global.getInt(app.getContentResolver(),
                    android.provider.Settings.Global.AIRPLANE_MODE_ON, -1));
            assertEquals(com.ubaid.queuepilot.offline.ConnectivityMonitor.State.OFFLINE,
                    com.ubaid.queuepilot.offline.ConnectivityMonitor.current(app));
            capture("c1-network-change");
            await("Saved services");
            awaitText("Retry live catalog");
            awaitText("Wash A");
            scenario.onActivity(activity -> {
                View area = activity.findViewById(R.id.dashContent);
                assertNull(findLabel(area, "Join queue"));
                assertNull(findLabel(area, "Book visit"));
            });
            capture("c1-offline");
        } finally {
            radio("disable");
        }
        await("Services");
        awaitText("Wash A");
        awaitText("Book visit");
        capture("c1-reconnected");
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

    private androidx.test.espresso.ViewInteraction dialogText(String text) {
        return onView(withText(text)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog());
    }

    private void clickVisible(androidx.test.espresso.ViewInteraction target) {
        target.perform(new androidx.test.espresso.ViewAction() {
            @Override public org.hamcrest.Matcher<View> getConstraints() {
                return androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(View.class);
            }
            @Override public String getDescription() { return "reveal the action in its scroll container"; }
            @Override public void perform(androidx.test.espresso.UiController ui, View v) {
                v.requestRectangleOnScreen(new android.graphics.Rect(0, 0, v.getWidth(), v.getHeight()), true);
                ui.loopMainThreadForAtLeast(180);
            }
        }).perform(click());
    }

    private void tap(int id) {
        scenario.onActivity(activity -> {
            View view = activity.findViewById(id);
            assertTrue("Missing or hidden control " + id, view != null && view.isShown());
            view.performClick();
        });
    }

    private boolean option(String key) {
        return "yes".equals(InstrumentationRegistry.getArguments().getString(key));
    }

    private void measure(String name) throws Exception {
        if (!option("frames")) return;
        Thread.sleep(300);
        runner.waitForIdleSync();
        String command = "dumpsys gfxinfo com.ubaid.queuepilot.local reset";
        android.os.ParcelFileDescriptor pipe = runner.getUiAutomation().executeShellCommand(command);
        try (java.io.BufferedReader input = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new android.os.ParcelFileDescriptor.AutoCloseInputStream(pipe)));
             java.io.PrintWriter out = new java.io.PrintWriter(new File(app.getExternalFilesDir(null), name + ".frames"))) {
            String line;
            while ((line = input.readLine()) != null) {
                if (line.matches(".*(Total frames|Janky frames|percentile|ViewRootImpl|Total View|Pipeline=).*"))
                    out.println(line);
            }
            out.println("Heap in use " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()));
        }
    }

    private void capture(String name) throws Exception {
        measure(name);
        if (option("targets") && !"entry-splash".equals(name)) {
            runner.waitForIdleSync();
            java.util.ArrayList<String> controls = new java.util.ArrayList<>();
            scenario.onActivity(activity -> measureTargets(activity.getWindow().getDecorView(), controls));
            try (java.io.PrintWriter out = new java.io.PrintWriter(new File(app.getExternalFilesDir(null), name + ".targets"))) {
                for (String control : controls) out.println(control);
            }
        }
        if (!"yes".equals(InstrumentationRegistry.getArguments().getString("evidence"))) return;
        if (!name.equals("entry-splash")) {
            Thread.sleep(650);
            runner.waitForIdleSync();
        }
        if (!name.equals("entry-splash")) {
            android.view.accessibility.AccessibilityNodeInfo tree = runner.getUiAutomation().getRootInActiveWindow();
            if (tree != null) {
                try (java.io.PrintWriter out = new java.io.PrintWriter(new File(app.getExternalFilesDir(null), name + ".txt"))) {
                    audit(tree, out, app.getResources().getDisplayMetrics().density);
                }
            }
        }
        Bitmap bitmap = runner.getUiAutomation().takeScreenshot();
        assertNotNull(bitmap);
        File path = new File(app.getExternalFilesDir(null), name + ".png");
        try (FileOutputStream output = new FileOutputStream(path)) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
        } finally { bitmap.recycle(); }
    }

    // Record geometry and semantics without writing names, field values or personal data.
    private void measureTargets(View view, java.util.List<String> rows) {
        if (!view.isShown()) return;
        if (view.isClickable() && view.isEnabled() && view.getWidth() > 0 && view.getHeight() > 0) {
            float density = view.getResources().getDisplayMetrics().density;
            int width = Math.round(view.getWidth()/density), height = Math.round(view.getHeight()/density);
            String id = "-";
            try { id = view.getResources().getResourceEntryName(view.getId()); }
            catch (android.content.res.Resources.NotFoundException generated) { /* no XML id */ }
            rows.add((Math.min(width, height) < 48 ? "CHECK " : "OK ") + view.getClass().getSimpleName()
                    + " " + id + " " + width + "x" + height);
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) measureTargets(group.getChildAt(i), rows);
        }
    }

    private void audit(android.view.accessibility.AccessibilityNodeInfo node,
                       java.io.PrintWriter out, float density) {
        if (node.isVisibleToUser() && node.isEnabled() && (node.isClickable() || node.isFocusable())) {
            android.graphics.Rect bounds = new android.graphics.Rect();
            node.getBoundsInScreen(bounds);
            out.printf(java.util.Locale.ROOT, "%s %s %s %dx%d %d,%d %s%n",
                    node.getClassName(), node.getViewIdResourceName(), node.isClickable() ? "click" : "focus",
                    Math.round(bounds.width()/density), Math.round(bounds.height()/density),
                    Math.round(bounds.left/density), Math.round(bounds.top/density),
                    hasLabel(node) ? "named" : "unlabelled");
        }
        for (int i=0; i<node.getChildCount(); i++) {
            android.view.accessibility.AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) audit(child, out, density);
        }
    }

    private boolean hasLabel(android.view.accessibility.AccessibilityNodeInfo node) {
        if (!android.text.TextUtils.isEmpty(node.getText()) ||
                !android.text.TextUtils.isEmpty(node.getContentDescription())) return true;
        android.view.accessibility.AccessibilityNodeInfo label = node.getLabeledBy();
        if (label != null && (!android.text.TextUtils.isEmpty(label.getText())
                || !android.text.TextUtils.isEmpty(label.getContentDescription()))) return true;
        for (int i=0; i<node.getChildCount(); i++) {
            android.view.accessibility.AccessibilityNodeInfo child = node.getChild(i);
            if (child != null && hasLabel(child)) return true;
        }
        return false;
    }

    private void awaitForm(int title) throws Exception {
        java.util.concurrent.atomic.AtomicBoolean ready = new java.util.concurrent.atomic.AtomicBoolean();
        for (int i = 0; i < 150; i++) {
            scenario.onActivity(activity -> {
                TextView heading = activity.findViewById(R.id.tvAuthTitle);
                if (heading != null && heading.isShown() && app.getString(title).contentEquals(heading.getText())
                        && activity.findViewById(R.id.btnPrimary).isEnabled()) ready.set(true);
            });
            if (ready.get()) return;
            Thread.sleep(150);
        }
        fail("Missing form " + app.getString(title));
    }

    // Only look up this test's newly generated address in the isolated Auth emulator.
    private void applyMail(String address, String action, String newPassword) throws Exception {
        com.ubaid.queuepilot.firebase.FirebaseManager manager =
                com.ubaid.queuepilot.firebase.FirebaseManager.getInstance();
        assertEquals("demo-queuenova", manager.getFirebaseApp().getOptions().getProjectId());
        java.net.HttpURLConnection connection = (java.net.HttpURLConnection) new java.net.URL(
                "http://10.0.2.2:9299/emulator/v1/projects/demo-queuenova/oobCodes").openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(8000);
        try (java.io.InputStream input = connection.getInputStream();
             java.util.Scanner reader = new java.util.Scanner(input, "UTF-8")) {
            org.json.JSONArray rows = new org.json.JSONObject(reader.useDelimiter("\\A").next()).getJSONArray("oobCodes");
            for (int i = 0; i < rows.length(); i++) {
                org.json.JSONObject row = rows.getJSONObject(i);
                if (address.equals(row.optString("email")) && action.equals(row.optString("requestType"))) {
                    String code = row.getString("oobCode");
                    if (newPassword == null) Tasks.await(manager.getAuth().applyActionCode(code), 20, TimeUnit.SECONDS);
                    else {
                        assertEquals(address, Tasks.await(manager.getAuth().verifyPasswordResetCode(code), 20, TimeUnit.SECONDS));
                        Tasks.await(manager.getAuth().confirmPasswordReset(code, newPassword), 20, TimeUnit.SECONDS);
                        try {
                            Tasks.await(manager.getAuth().verifyPasswordResetCode(code), 20, TimeUnit.SECONDS);
                            fail("Reset link was reusable");
                        } catch (java.util.concurrent.ExecutionException expected) {
                            assertTrue(expected.getCause() instanceof com.google.firebase.auth.FirebaseAuthException);
                        }
                    }
                    return;
                }
            }
            fail("No verification mail for new customer");
        } finally { connection.disconnect(); }
    }

    @Test public void onboarding() throws Exception {
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        String address = "driver-" + java.util.UUID.randomUUID() + "@example.test";
        String pass = "Demo!" + java.util.UUID.randomUUID() + "7";
        try (ActivityScenario<MainActivity> session = ActivityScenario.launch(MainActivity.class)) {
            scenario = session;
            Thread.sleep(2400);
            tap(R.id.btnSignIn);
            tap(R.id.roleCustomer);
            tap(R.id.btnSecondary);
            awaitForm(R.string.auth_register_title);
            session.onActivity(activity -> {
                ((TextView) activity.findViewById(R.id.etEmail)).setText(address);
                ((TextView) activity.findViewById(R.id.etPassword)).setText(pass);
                ((TextView) activity.findViewById(R.id.etConfirm)).setText(pass);
            });
            tap(R.id.btnPrimary);
            awaitForm(R.string.auth_verify_title);
            capture("entry-verify");
            applyMail(address, "VERIFY_EMAIL", null);
            tap(R.id.btnPrimary);
            awaitForm(R.string.onboard_profile_title);
            capture("entry-onboard");
            session.onActivity(activity -> ((TextView) activity.findViewById(R.id.etFullName)).setText("Test Driver"));
            tap(R.id.btnPrimary);
            await("Hello");
            assertEquals("CUSTOMER", Tasks.await(new com.ubaid.queuepilot.repositories.UserRepository().getMyProfile(),
                    20, TimeUnit.SECONDS).getData().getRole());
            capture("entry-new-home");
        } finally { auth.signOut(); }
        String replacement = "Demo!" + java.util.UUID.randomUUID() + "9";
        try {
            assertTrue(Tasks.await(auth.sendPasswordReset(address), 20, TimeUnit.SECONDS).isSuccess());
            applyMail(address, "PASSWORD_RESET", replacement);
            assertFalse(Tasks.await(auth.signIn(address, pass), 20, TimeUnit.SECONDS).isSuccess());
            assertTrue(Tasks.await(auth.signIn(address, replacement), 20, TimeUnit.SECONDS).isSuccess());
        } finally { auth.signOut(); }
    }

    @Test public void entry() throws Exception {
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        try (ActivityScenario<MainActivity> session = ActivityScenario.launch(MainActivity.class)) {
            scenario = session;
            java.util.concurrent.atomic.AtomicBoolean formation = new java.util.concurrent.atomic.AtomicBoolean();
            session.onActivity(activity -> {
                View logo = activity.findViewById(R.id.novaFormationView);
                formation.set(logo != null && logo.isShown());
            });
            if (formation.get()) capture("entry-splash");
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
            runner.waitForIdleSync();
            capture("entry-invalid");
            session.onActivity(activity -> {
                View error = activity.findViewById(com.google.android.material.R.id.textinput_error);
                assertNotNull(error);
                android.graphics.Rect visible = new android.graphics.Rect();
                assertTrue("Error below the fold", error.getGlobalVisibleRect(visible));
                assertTrue("Validation message clipped", visible.height() >= error.getHeight() - 2);
            });
            if (option("keyboard")) {
                session.onActivity(activity -> {
                    View field = activity.findViewById(R.id.etEmail);
                    assertTrue(field.hasFocus());
                    assertTrue(androidx.core.view.ViewCompat.isAccessibilityHeading(activity.findViewById(R.id.tvAuthTitle)));
                    activity.getSystemService(android.view.inputmethod.InputMethodManager.class)
                            .showSoftInput(field, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                });
                awaitKeyboard(R.id.etEmail);
                capture("entry-keyboard");
                session.onActivity(activity -> {
                    View field = activity.findViewById(R.id.etEmail);
                    android.graphics.Rect visible = new android.graphics.Rect();
                    assertTrue(field.getGlobalVisibleRect(visible));
                    assertTrue(visible.height() >= field.getHeight() - 2);
                    assertTrue(androidx.core.view.ViewCompat.getRootWindowInsets(field)
                            .isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()));
                    assertNotNull(field.createAccessibilityNodeInfo().getError());
                });
                androidx.test.espresso.Espresso.closeSoftKeyboard();
            }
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

    public static void signInDemo(AuthRepository auth, String user) throws Exception {
        assertEquals("demo-queuenova", com.ubaid.queuepilot.firebase.FirebaseManager.getInstance()
                .getFirebaseApp().getOptions().getProjectId());
        assertTrue(Tasks.await(auth.signIn(user + "@example.test", "Local-only-42!"), 30, TimeUnit.SECONDS).isSuccess());
    }

    private void awaitKeyboard(int fieldId) throws InterruptedException {
        long deadline = android.os.SystemClock.uptimeMillis() + 12000;
        java.util.concurrent.atomic.AtomicBoolean keyboard = new java.util.concurrent.atomic.AtomicBoolean();
        do {
            Thread.sleep(150);
            scenario.onActivity(activity -> {
                View field = activity.findViewById(fieldId);
                androidx.core.view.WindowInsetsCompat insets =
                        androidx.core.view.ViewCompat.getRootWindowInsets(field);
                keyboard.set(insets != null && insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()));
            });
        } while (!keyboard.get() && android.os.SystemClock.uptimeMillis() < deadline);
        assertTrue("IME not visible. Check the AVD hardware keyboard preference.", keyboard.get());
    }

    private void searchWithKeyboard() throws Exception {
        java.util.concurrent.atomic.AtomicInteger original = new java.util.concurrent.atomic.AtomicInteger();
        scenario.onActivity(activity -> {
            original.set(activity.findViewById(R.id.dashNav).getHeight());
            android.widget.EditText search = activity.findViewById(R.id.dashSearch);
            assertTrue(search.requestFocus());
            search.setText("Center");
            activity.getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .showSoftInput(search, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
        awaitKeyboard(R.id.dashSearch);
        Thread.sleep(900);
        capture("catalog-keyboard");
        scenario.onActivity(activity -> {
            View bar = activity.findViewById(R.id.dashNav);
            View field = activity.findViewById(R.id.dashSearch);
            android.graphics.Rect visible = new android.graphics.Rect();
            assertTrue("Navigation grew from " + original.get() + " to " + bar.getHeight(),
                    bar.getHeight() <= original.get() + 2);
            assertTrue("Search hidden", field.getGlobalVisibleRect(visible));
            assertTrue("Search clipped to " + visible.height() + " of " + field.getHeight(),
                    visible.height() >= field.getHeight() - 2);
        });
        androidx.test.espresso.Espresso.closeSoftKeyboard();
        scenario.recreate();
        await("Service centers");
        awaitText("View services");
        scenario.onActivity(activity -> {
            android.widget.EditText search = activity.findViewById(R.id.dashSearch);
            assertEquals("Center", search.getText().toString());
            assertEquals(R.id.dash_services,
                    ((BottomNavigationView) activity.findViewById(R.id.dashNav)).getSelectedItemId());
            search.setText("");
        });
    }

    private void workspace(String user, String home, int[] ids, String[] pages) throws Exception {
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        android.content.SharedPreferences appearance = app.getSharedPreferences("nova_appearance", 0);
        int previous = appearance.getInt("mode", 2);
        boolean light = "yes".equals(InstrumentationRegistry.getArguments().getString("platinum"));
        assertTrue(appearance.edit().putInt("mode", light ? 1 : 2).commit());
        signInDemo(auth, user);
        app.getSharedPreferences("queuenova_session", 0).edit().putString("org_" + user, "A").apply();
        try (ActivityScenario<MainActivity> session = ActivityScenario.launch(MainActivity.class)) {
            scenario = session;
            await(home);
            Thread.sleep(2200);
            checkWorkspace();
            capture(user + "-home");
            if (option("frames")) {
                for (int i = 0; i < 3; i++) {
                    int delta = i == 2 ? -8000 : 1200;
                    session.onActivity(activity -> ((androidx.core.widget.NestedScrollView)
                            activity.findViewById(R.id.dashScroll)).smoothScrollBy(0, delta));
                    Thread.sleep(700);
                }
                measure(user + "-scroll");
                for (int i = 0; i < (option("stress") ? 20 : 5); i++) {
                    tap(R.id.dashProfile);
                    await("My account");
                    tap(R.id.dashBack);
                    await(home);
                    Thread.sleep(550);
                    measure(user + "-cycle" + i);
                }
            }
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
                    if (option("keyboard")) searchWithKeyboard();
                    label("View services");
                    await("Services");
                    capture(user + "-services");
                    savedServices();
                    tap(R.id.dashBack);
                    await("Service centers");
                }
                if (tab == R.id.admin_analytics && option("details")) {
                    awaitText("Daily token counts");
                    session.onActivity(activity -> {
                        android.view.ViewGroup columns = activity.findViewById(R.id.admin_trend_columns);
                        assertNotNull(columns);
                        assertTrue(columns.getChildCount() > 0);
                        int min = Math.round(48 * activity.getResources().getDisplayMetrics().density);
                        for (int index = 0; index < columns.getChildCount(); index++) {
                            View column = columns.getChildAt(index);
                            assertTrue(column.isClickable() && column.isFocusable());
                            assertNotNull(column.getContentDescription());
                            assertTrue(column.getWidth() >= min && column.getHeight() >= min);
                        }
                    });
                    label("Daily token counts");
                    dialogText("Daily token counts").check(androidx.test.espresso.assertion.ViewAssertions
                            .matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
                    capture("admina-daily");
                    androidx.test.espresso.Espresso.pressBack();
                    label("Save CSV");
                    clickVisible(dialogText("Choose location"));
                    awaitWindow(".documentsui");
                    assertTrue(runner.getUiAutomation().performGlobalAction(
                            android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK));
                    awaitWindow(app.getPackageName());
                    // Cancelling the picker leaves the export dialog in front of the activity.
                    clickVisible(dialogText("Cancel"));
                    await("Insights");
                    awaitText("Save CSV");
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
                    clickVisible(onView(withText("Team management")));
                    await("Team");
                    capture("admina-team");
                    clickVisible(onView(withText("Link staff")));
                    capture("admina-link");
                    clickVisible(dialogText("Review"));
                    clickVisible(dialogText("Cancel"));
                    tap(R.id.dashBack);
                    await("Manage");
                    clickVisible(onView(withText("Service bays")));
                    await("Service bays");
                    capture("admina-bays");
                    tap(R.id.dashBack);
                    await("Manage");
                    clickVisible(onView(withText("Service catalog")));
                    await("Service catalog");
                    capture("admina-services");
                    tap(R.id.dashBack);
                    await("Manage");
                }
                if (tab == R.id.staff_scan) {
                    clickVisible(onView(withText("Scan or enter code")));
                    clickVisible(dialogText("Appointment"));
                    if (option("camera")) cameraFallback();
                    else clickVisible(dialogText("Enter pass code manually"));
                    onView(androidx.test.espresso.matcher.ViewMatchers.withContentDescription("Full private pass code"))
                            .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                            .check((field, missing) -> {
                                if (missing != null) throw missing;
                                int target = field.getResources().getDimensionPixelSize(R.dimen.touch_target_min);
                                android.graphics.Rect visible = new android.graphics.Rect();
                                assertTrue(field.getGlobalVisibleRect(visible));
                                assertTrue("Manual pass target", visible.width() >= target && visible.height() >= target);
                            });
                    capture("s1-manual");
                    clickVisible(dialogText("Verify"));
                    dialogText("Enter pass code").check(androidx.test.espresso.assertion.ViewAssertions
                            .matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
                    clickVisible(dialogText("Cancel"));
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
            onView(withText(R.string.workspace_connection))
                    .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click());
            onView(withText(R.string.workspace_recheck))
                    .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click());
            onView(withText(R.string.workspace_recovery))
                    .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(
                            androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
            capture(user + "-states");
            clickVisible(dialogText("Done"));
            label("Appearance");
            capture(user + "-appearance");
            clickVisible(dialogText("Cancel"));
            tap(R.id.dashNotifications);
            await("Notifications");
            capture(user + "-notifications");
            if ("c1".equals(user)) {
                awaitText("View record");
                if (option("details")) {
                    label("Older messages");
                    awaitText("Newer messages");
                    capture("c1-older");
                    label("Newer messages");
                    awaitText("View record");
                }
                session.onActivity(activity -> {
                    View record = findLabel(activity.findViewById(R.id.dashContent), "View record");
                    assertNotNull(record);
                    record.performClick();
                });
                runner.waitForIdleSync();
                Thread.sleep(1300);
                capture("c1-detail");
                clickVisible(dialogText("Close"));
            }
            session.recreate();
            await("Notifications");
            tap(R.id.dashBack);
            await("My account");
            tap(R.id.dashBack);
            await(pages[pages.length - 1]);
            if ("c1".equals(user)) {
                tap(R.id.dashProfile);
                await("My account");
                label("Appearance");
                dialogText(light ? "Midnight" : "Platinum").perform(click());
                runner.waitForIdleSync();
                assertEquals(light ? 2 : 1, appearance.getInt("mode", 0));
                await("My account");
                capture("c1-theme-switch");
                label("Appearance");
                clickVisible(dialogText("System"));
                runner.waitForIdleSync();
                await("My account");
                assertEquals(-1, appearance.getInt("mode", 0));
                session.recreate();
                await("My account");
                session.onActivity(activity -> assertEquals(
                        android.content.res.Resources.getSystem().getConfiguration().uiMode & 48,
                        activity.getResources().getConfiguration().uiMode & 48));
                capture("c1-system");
            }
        } finally {
            assertTrue(appearance.edit().putInt("mode", previous).commit());
            auth.signOut();
            app.getSharedPreferences("queuenova_session", 0).edit().remove("org_" + user).apply();
        }
    }

    // A cold system activity or a rotating scanner can briefly have no accessible root.
    private android.view.accessibility.AccessibilityNodeInfo awaitWindow(String packageName)
            throws InterruptedException {
        long deadline = android.os.SystemClock.uptimeMillis() + 15000;
        do {
            android.view.accessibility.AccessibilityNodeInfo root =
                    runner.getUiAutomation().getRootInActiveWindow();
            if (root != null && root.getPackageName() != null) {
                String current = root.getPackageName().toString();
                if (packageName.startsWith(".") ? current.endsWith(packageName) : current.equals(packageName))
                    return root;
            }
            Thread.sleep(150);
        } while (android.os.SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("No active window for " + packageName);
    }

    private boolean denyCamera(android.view.accessibility.AccessibilityNodeInfo node) {
        if ("com.android.permissioncontroller:id/permission_deny_button".equals(node.getViewIdResourceName())
                && node.isVisibleToUser() && node.isEnabled())
            return node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
        for (int i = 0; i < node.getChildCount(); i++) {
            android.view.accessibility.AccessibilityNodeInfo child = node.getChild(i);
            if (child != null && denyCamera(child)) return true;
        }
        return false;
    }

    private void cameraFallback() throws Exception {
        assertEquals("sdk_gphone16k_x86_64", android.os.Build.MODEL);
        assertEquals("com.ubaid.queuepilot.local", app.getPackageName());
        boolean granted = app.checkSelfPermission(android.Manifest.permission.CAMERA)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        clickVisible(dialogText("Scan QR using camera"));
        android.app.UiAutomation automation = runner.getUiAutomation();
        Thread.sleep(2500);
        if (granted) {
            capture("scanner-virtual");
            assertTrue(automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK));
        } else {
            android.view.accessibility.AccessibilityNodeInfo window = awaitWindow(".permissioncontroller");
            capture("scanner-permission");
            // The scanner can rotate while the system permission window is opening.
            // Walk a fresh tree instead of retaining a stale window across capture.
            boolean denied = false;
            for (int i = 0; i < 30 && !denied; i++) {
                window = automation.getRootInActiveWindow();
                if (window != null && window.getPackageName() != null
                        && window.getPackageName().toString().endsWith(".permissioncontroller")) {
                    denied = denyCamera(window);
                }
                if (!denied) Thread.sleep(150);
            }
            assertTrue("Unable to locate OS camera denial action", denied);
            Thread.sleep(1500);
            window = awaitWindow(app.getPackageName());
            for (android.view.accessibility.AccessibilityNodeInfo node : window.findAccessibilityNodeInfosByText("OK"))
                if (node.isClickable() && "OK".contentEquals(node.getText()))
                    node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
        }
        Thread.sleep(1600);
        dialogText("Enter pass code").check(androidx.test.espresso.assertion.ViewAssertions
                .matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
    }

    private void followQueue() throws Exception {
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        signInDemo(auth, "c2");
        try (ActivityScenario<MainActivity> session = ActivityScenario.launch(MainActivity.class)) {
            scenario = session;
            await("Hello");
            capture("pulse-ready");
            for (int i = 3; i >= 0; i--) {
                awaitText(app.getString(R.string.workspace_rank, String.valueOf(i)));
                capture("pulse-rank" + i);
            }
            awaitText("Your turn has been called");
            capture("pulse-called");
            awaitText("Arrival verified");
            session.onActivity(activity -> assertNull(findLabel(activity.findViewById(R.id.dashContent), "QR pass")));
            capture("pulse-arrived");
            awaitText("Service in progress");
            capture("pulse-serving");
            awaitText("Skip the waiting room.");
            capture("pulse-finished");
            tap(R.id.dash_bookings);
            await("Visits");
            label("Past");
            awaitText("TOKEN • COMPLETED");
            capture("pulse-past");
        } finally { auth.signOut(); }
    }

    // Optional 251-record, six-page and two-assignment probe. All records are
    // scoped to the new center created by security-tests/avd-catalog.test.mjs.
    private void catalogScale(String center, boolean staff) throws Exception {
        assertTrue(center.matches("0load[a-f0-9]{16}"));
        assertEquals("sdk_gphone16k_x86_64", android.os.Build.MODEL);
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        signInDemo(auth, staff ? center : "c1");
        android.content.SharedPreferences prefs = app.getSharedPreferences("queuenova_session", 0);
        if (staff) prefs.edit().putString("org_" + center, center).apply();
        try (ActivityScenario<MainActivity> session = ActivityScenario.launch(MainActivity.class)) {
            scenario = session;
            if (staff) {
                await("Service floor");
                awaitText("Assigned services • 2");
                awaitText("Detail 001");
                session.onActivity(activity -> {
                    View row = findLabel(activity.findViewById(R.id.dashContent), "Detail 001");
                    View action = null;
                    while (row != null && row.getParent() instanceof View && action == null) {
                        row = (View) row.getParent();
                        action = findLabel(row, "Open service");
                    }
                    assertNotNull(action);
                    assertTrue(action.performClick());
                });
                await("Service queues");
                tap(R.id.staff_bays);
                await("Service bays");
                awaitText("Second assigned bay");
                session.onActivity(activity -> {
                    View content = activity.findViewById(R.id.dashContent);
                    assertNull(findLabel(content, "First assigned bay"));
                    assertNull(findLabel(content, "Unassigned service bay"));
                });
                capture("scale-staff");
                if (option("suspendScan")) {
                    assertEquals(android.content.pm.PackageManager.PERMISSION_GRANTED,
                            app.checkSelfPermission(android.Manifest.permission.CAMERA));
                    tap(R.id.staff_scan);
                    await("Scan pass");
                    clickVisible(onView(withText("Scan or enter code")));
                    clickVisible(dialogText("Appointment"));
                    clickVisible(dialogText("Scan QR using camera"));
                    // The host suspends this new test identity while CaptureActivity
                    // has focus, then cancels scanning. No scan may be acted upon.
                    awaitForm(R.string.onboard_blocked_title);
                    capture("revoked-scanner");
                    assertTrue(awaitWindow(app.getPackageName())
                            .findAccessibilityNodeInfosByText("Enter pass code").isEmpty());
                    session.onActivity(activity -> assertTrue(
                            activity.findViewById(R.id.tvAuthTitle).hasWindowFocus()));
                }
                return;
            }
            await("Hello");
            tap(R.id.dash_services);
            await("Service centers");
            awaitText(center);
            session.onActivity(activity -> ((android.widget.EditText)
                    activity.findViewById(R.id.dashSearch)).setText(center));
            label("View services");
            await("Services");
            for (int first = 0; first <= 250; first += 50) {
                final int start = first, end = Math.min(first + 49, 250);
                awaitText(detailName(end));
                session.onActivity(activity -> {
                    View content = activity.findViewById(R.id.dashContent);
                    for (int i = start; i <= end; i++) assertNotNull(detailName(i), findLabel(content, detailName(i)));
                    if (start > 0) assertNull(findLabel(content, detailName(start - 1)));
                    assertNull(findLabel(content, detailName(end + 1)));
                    assertEquals(end < 250, findLabel(content, "Next page") != null);
                    ((androidx.core.widget.NestedScrollView) activity.findViewById(R.id.dashScroll))
                            .smoothScrollTo(0, content.getHeight());
                });
                Thread.sleep(800);
                capture("scale-page-" + first);
                if (end < 250) label("Next page");
            }
        } finally {
            auth.signOut();
            if (staff) prefs.edit().remove("org_" + center).apply();
        }
    }

    private String detailName(int index) {
        return String.format(java.util.Locale.ROOT, "Detail %03d", index);
    }

    @Test public void customer() throws Exception {
        String center = InstrumentationRegistry.getArguments().getString("catalogCenter");
        if (center != null) { catalogScale(center, false); return; }
        if (option("observeQueue")) { followQueue(); return; }
        workspace("c1", "Hello", new int[]{R.id.dash_services,R.id.dash_ai,R.id.dash_bookings,R.id.dash_garage},
                new String[]{"Service centers","Nova","Visits","My garage"});
    }

    @Test public void staff() throws Exception {
        String center = InstrumentationRegistry.getArguments().getString("catalogCenter");
        if (center != null) { catalogScale(center, true); return; }
        workspace("s1", "Service floor", new int[]{R.id.staff_queues,R.id.staff_scan,R.id.staff_visits,R.id.staff_bays},
                new String[]{"Service queues","Scan pass","Appointments","Service bays"});
    }

    // The host creates only a new, isolated demo center and suspends this temporary
    // administrator during document selection. No existing membership is modified.
    private void revokedExport(String user) throws Exception {
        assertTrue(user.matches("hold[a-f0-9]{16}"));
        assertEquals("sdk_gphone16k_x86_64", android.os.Build.MODEL);
        new FirebaseConnectionInstrumentedTest().configuredFirebaseInstancesAreAvailable();
        AuthRepository auth = new AuthRepository();
        auth.signOut();
        signInDemo(auth, user);
        android.content.SharedPreferences prefs = app.getSharedPreferences("queuenova_session", 0);
        prefs.edit().putString("org_" + user, user).apply();
        try (ActivityScenario<MainActivity> session = ActivityScenario.launch(MainActivity.class)) {
            scenario = session;
            await("Center overview");
            tap(R.id.admin_analytics);
            await("Insights");
            label("Save CSV");
            clickVisible(dialogText("Choose location"));
            awaitWindow(".documentsui");
            // The host dismisses the picker only after committing the revocation.
            awaitWindow(app.getPackageName());
            awaitForm(R.string.onboard_blocked_title);
            capture("revoked-export");
            assertTrue("Export controls remained after revocation", awaitWindow(app.getPackageName())
                    .findAccessibilityNodeInfosByText("Choose location").isEmpty());
            session.onActivity(activity -> assertTrue("Blocked account must regain window focus",
                    activity.findViewById(R.id.tvAuthTitle).hasWindowFocus()));
        } finally {
            auth.signOut();
            prefs.edit().remove("org_" + user).apply();
        }
    }

    @Test public void administrator() throws Exception {
        String revoked = InstrumentationRegistry.getArguments().getString("revokedAdmin");
        if (revoked != null) { revokedExport(revoked); return; }
        workspace("admina", "Center overview", new int[]{R.id.admin_operations,R.id.admin_analytics,R.id.admin_more},
                new String[]{"Operations","Insights","Manage"});
    }
}
