package com.ubaid.queuepilot.fragments.auth;

import android.os.Bundle;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.firebase.FirebaseManager;

/** Resume an existing Firebase session without replacing the branded welcome screen. */
public final class SessionResume {
    private SessionResume() {}
    public static void openIfSignedIn(Fragment welcome) {
        if (!welcome.isAdded() || welcome.getView() == null) return;
        welcome.getView().post(() -> {
            if (!welcome.isAdded() || welcome.getView() == null
                    || !welcome.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                    || welcome.getParentFragmentManager().isStateSaved()
                    || !FirebaseManager.getInstance().isSignedIn()) return;
            NavController nav = NavHostFragment.findNavController(welcome);
            if (nav.getCurrentDestination() == null || nav.getCurrentDestination().getId() != R.id.welcomeFragment) return;
            Bundle args = new Bundle();
            args.putBoolean("registration_requested", false);
            nav.navigate(R.id.action_welcome_to_login, args);
        });
    }
}
