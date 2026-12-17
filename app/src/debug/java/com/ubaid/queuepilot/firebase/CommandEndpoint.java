package com.ubaid.queuepilot.firebase;

public final class CommandEndpoint {
    private CommandEndpoint() {}
    public static String address() {
        FirebaseManager m = FirebaseManager.getInstance();
        return "demo-queuenova".equals(m.getFirebaseApp().getOptions().getProjectId())
                && (DemoApplication.HOST + ":8085").equals(m.getFirestore().getFirestoreSettings().getHost())
                ? "http://" + DemoApplication.HOST + ":8189/command" : null;
    }
}
