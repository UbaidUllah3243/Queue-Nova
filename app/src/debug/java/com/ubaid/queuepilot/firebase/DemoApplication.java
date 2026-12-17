package com.ubaid.queuepilot.firebase;

import android.app.Application;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

/** Debug-only bootstrap, before activities and background workers. */
public final class DemoApplication extends Application {
    public static final String HOST = com.ubaid.queuepilot.BuildConfig.DEMO_HOST;
    @Override public void onCreate() {
        super.onCreate();
        if (!"com.ubaid.queuepilot.local".equals(getPackageName())) {
            throw new IllegalStateException("Expected an isolated install");
        }
        FirebaseOptions options = new FirebaseOptions.Builder()
                .setProjectId("demo-queuenova")
                .setApplicationId("1:123456789012:android:0123456789abcdef012345")
                .setApiKey("demo-queuenova-local-emulator-only")
                .build();
        FirebaseApp.initializeApp(this, options);
        FirebaseManager manager = FirebaseManager.getInstance();
        manager.getAuth().useEmulator(HOST, 9299);
        manager.getFirestore().useEmulator(HOST, 8085);
    }
}
