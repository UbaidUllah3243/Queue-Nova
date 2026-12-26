
package com.ubaid.queuepilot;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.ubaid.queuepilot.databinding.ActivityMainBinding;
import com.ubaid.queuepilot.views.NovaFormationView;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    private View splashOverlay;
    private boolean formationStarted;
    private final Runnable splashTimeout = this::removeSplashImmediately;

    private ValueAnimator formationAnimator;

    private Drawable previousBackground;

    private WindowInsetsControllerCompat insetsController;

    private boolean previousLightStatusBars;
    private boolean previousLightNavigationBars;

    private View navigationView;

    private int previousAccessibility;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        SplashScreen splashScreen =
                SplashScreen.installSplashScreen(this);

        com.ubaid.queuepilot.views.NovaWorkspaceUi.applyTheme(this);
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(
                getLayoutInflater()
        );

        setContentView(binding.getRoot());

        configureWindowInsets();
        boolean night = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat bars=WindowCompat.getInsetsController(getWindow(),binding.getRoot());
        bars.setAppearanceLightStatusBars(!night);
        bars.setAppearanceLightNavigationBars(!night);

        // Avoid replaying the splash animation
        // when the Activity is recreated.
        if (savedInstanceState == null) {

            prepareSplashScreen();
            // The system exit callback is not guaranteed for every launch path.
            binding.getRoot().postDelayed(this::startFormationAnimation, 80L);
            binding.getRoot().postDelayed(splashTimeout, 700L);

            splashScreen.setOnExitAnimationListener(
                    splashScreenViewProvider -> {

                        splashScreenViewProvider.remove();

                        if (!isFinishing()
                                && !isDestroyed()) {

                            startFormationAnimation();
                        }
                    }
            );
        }
    }

    private void configureWindowInsets() {

        ViewCompat.setOnApplyWindowInsetsListener(
                binding.getRoot(),
                (view, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.displayCutout()
                    );
                    Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());

                    view.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            Math.max(systemBars.bottom, ime.bottom)
                    );

                    // Clear system bar and cutout insets so child views (such as
                    // BottomNavigationView) never apply duplicate bottom padding.
                    // Keep IME insets intact so workspace controllers can hide
                    // BottomNavigationView cleanly when the soft keyboard opens.
                    return new WindowInsetsCompat.Builder(insets)
                            .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.NONE)
                            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.NONE)
                            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.NONE)
                            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.NONE)
                            .build();
                }
        );
    }

    private void prepareSplashScreen() {

        ViewGroup root = binding.getRoot();

        previousBackground = root.getBackground();

        root.setBackgroundColor(
                Color.parseColor("#0B1020")
        );

        insetsController =
                WindowCompat.getInsetsController(
                        getWindow(), root
                );

        previousLightStatusBars =
                insetsController.isAppearanceLightStatusBars();

        previousLightNavigationBars =
                insetsController.isAppearanceLightNavigationBars();

        insetsController.setAppearanceLightStatusBars(false);

        insetsController.setAppearanceLightNavigationBars(false);

        navigationView =
                findViewById(R.id.navHostFragment);

        previousAccessibility =
                navigationView.getImportantForAccessibility();

        navigationView.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        );

        splashOverlay = getLayoutInflater().inflate(
                R.layout.layout_splash_formation,
                root,
                false
        );

        root.addView(splashOverlay);
    }

    private void startFormationAnimation() {

        if (splashOverlay == null || formationStarted || isFinishing() || isDestroyed()) {
            return;
        }
        formationStarted = true;

        NovaFormationView logo =
                splashOverlay.findViewById(
                        R.id.novaFormationView
                );

        TextView appName =
                splashOverlay.findViewById(
                        R.id.tvSplashAppName
                );

        TextView tagline =
                splashOverlay.findViewById(
                        R.id.tvSplashTagline
                );

        applyBrandText(appName);

        formationAnimator =
                ValueAnimator.ofFloat(0f, 1f);

        formationAnimator.setDuration(320);

        formationAnimator.setInterpolator(
                new LinearInterpolator()
        );

        formationAnimator.addUpdateListener(animation -> {

            float progress =
                    (float) animation.getAnimatedValue();

            logo.setProgress(progress);

            float textProgress = Math.max(
                    0f,
                    Math.min(
                            1f,
                            (progress - 0.68f) / 0.32f
                    )
            );

            appName.setAlpha(textProgress);

            tagline.setAlpha(textProgress);

            appName.setTranslationY(
                    16f * (1f - textProgress)
            );

            tagline.setTranslationY(
                    12f * (1f - textProgress)
            );
        });

        formationAnimator.addListener(
                new AnimatorListenerAdapter() {

                    @Override
                    public void onAnimationEnd(
                            Animator animation) {

                        if (!isFinishing()
                                && !isDestroyed()) {

                            finishSplashScreen();
                        }
                    }
                }
        );

        formationAnimator.start();
    }

    private void applyBrandText(TextView textView) {

        SpannableString brandName =
                new SpannableString(
                        getString(R.string.app_name)
                );

        int novaStart =
                brandName.toString().indexOf("Nova");

        if (novaStart >= 0) {

            brandName.setSpan(
                    new ForegroundColorSpan(
                            Color.parseColor("#22D3EE")
                    ),
                    novaStart,
                    brandName.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }

        textView.setText(brandName);
    }

    private void finishSplashScreen() {
        if (splashOverlay == null) return;
        splashOverlay.animate().alpha(0f).setDuration(100L).setStartDelay(0L)
                .withEndAction(this::removeSplashImmediately).start();
    }

    private void removeSplashImmediately() {
        if (splashOverlay == null || binding == null) return;
        View old = splashOverlay;
        splashOverlay = null;
        old.animate().cancel();
        binding.getRoot().removeView(old);
        binding.getRoot().removeCallbacks(splashTimeout);
        binding.getRoot().setBackground(previousBackground);
        insetsController.setAppearanceLightStatusBars(previousLightStatusBars);
        insetsController.setAppearanceLightNavigationBars(previousLightNavigationBars);
        navigationView.setImportantForAccessibility(previousAccessibility);
    }

    @Override
    protected void onDestroy() {

        if (binding != null) binding.getRoot().removeCallbacks(splashTimeout);
        if (formationAnimator != null) {

            formationAnimator.removeAllListeners();

            formationAnimator.removeAllUpdateListeners();

            formationAnimator.cancel();
        }

        if (splashOverlay != null) {

            splashOverlay.animate().cancel();
        }

        super.onDestroy();
    }
}
