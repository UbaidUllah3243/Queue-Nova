package com.ubaid.queuepilot.views;

import android.animation.ValueAnimator;
import android.os.Build;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public final class AtelierMotion {
    private AtelierMotion() {}

    public static boolean enabled(View view) {
        return Build.VERSION.SDK_INT >= 26 ? ValueAnimator.areAnimatorsEnabled()
                : Settings.Global.getFloat(view.getContext().getContentResolver(),
                        Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0;
    }

    public static void enter(View view) {
        view.animate().cancel();
        view.setAlpha(1f);
        view.setTranslationY(0);
        if (!enabled(view)) return;
        view.setTranslationY(6 * view.getResources().getDisplayMetrics().density);
        view.setAlpha(0.7f);
        view.animate().translationY(0).alpha(1).setStartDelay(0).setDuration(160)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    public static void select(View view) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }
}
