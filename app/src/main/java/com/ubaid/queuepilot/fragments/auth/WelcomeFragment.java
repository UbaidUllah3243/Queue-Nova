
package com.ubaid.queuepilot.fragments.auth;

import android.animation.ValueAnimator;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.color.MaterialColors;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.databinding.FragmentWelcomeBinding;

public class WelcomeFragment extends Fragment {

    private FragmentWelcomeBinding binding;

    private ViewTreeObserver.OnGlobalLayoutListener
            splashLayoutListener;

    public WelcomeFragment() {
        super(R.layout.fragment_welcome);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        binding = FragmentWelcomeBinding.bind(view);

        applyBrandWordmark();

        configureButtons();

        if (savedInstanceState == null) {

            waitForSplashCompletion(view);
        }
    }

    private void applyBrandWordmark() {

        String appName =
                getString(R.string.app_name);

        SpannableString wordmark =
                new SpannableString(appName);

        int novaStart =
                appName.indexOf("Nova");

        int accentColor =
                MaterialColors.getColor(
                        binding.tvWelcomeBrand,
                        com.google.android.material.R.attr.colorSecondary
                );

        if (novaStart >= 0) {

            wordmark.setSpan(
                    new ForegroundColorSpan(accentColor),
                    novaStart,
                    wordmark.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }

        binding.tvWelcomeBrand.setText(wordmark);
    }

    private void configureButtons() {

        binding.btnContinue.setOnClickListener(
                view -> openAccountScreen(true)
        );

        binding.btnSignIn.setOnClickListener(
                view -> openAccountScreen(false)
        );
    }

    private void openAccountScreen(
            boolean registrationRequested) {

        NavController navController =
                NavHostFragment.findNavController(this);

        if (navController.getCurrentDestination() == null
                || navController.getCurrentDestination().getId()
                != R.id.welcomeFragment) {

            return;
        }

        Bundle arguments = new Bundle();

        arguments.putBoolean(
                "registration_requested",
                registrationRequested
        );

        // Temporary authentication entry.
        // Separate registration and login screens
        // will be connected during Phase 4.

        navController.navigate(
                R.id.action_welcome_to_login,
                arguments
        );
    }

    private void waitForSplashCompletion(View view) {

        view.post(() -> {

            if (binding == null
                    || binding.getRoot() != view
                    || !isAdded()) {

                return;
            }

            View splashOverlay =
                    requireActivity().findViewById(
                            R.id.splashContainer
                    );

            if (splashOverlay == null) {

                startEntranceAnimations();

                return;
            }

            splashLayoutListener = () -> {

                if (binding == null || !isAdded()) {
                    return;
                }

                View currentSplash =
                        requireActivity().findViewById(
                                R.id.splashContainer
                        );

                if (currentSplash == null) {

                    removeSplashLayoutListener();

                    startEntranceAnimations();
                }
            };

            view.getViewTreeObserver()
                    .addOnGlobalLayoutListener(
                            splashLayoutListener
                    );
        });
    }

    private void removeSplashLayoutListener() {

        if (binding != null
                && splashLayoutListener != null) {

            ViewTreeObserver observer =
                    binding.getRoot().getViewTreeObserver();

            if (observer.isAlive()) {

                observer.removeOnGlobalLayoutListener(
                        splashLayoutListener
                );
            }
        }

        splashLayoutListener = null;
    }

    private void startEntranceAnimations() {

        if (binding == null) {
            return;
        }

        if (Build.VERSION.SDK_INT
                >= Build.VERSION_CODES.O
                && !ValueAnimator.areAnimatorsEnabled()) {

            return;
        }

        animateEntrance(
                binding.welcomeBrand,
                0L,
                400L,
                12f
        );

        animateEntrance(
                binding.welcomeHeadline,
                100L,
                400L,
                18f
        );

        animateEntrance(
                binding.welcomeFeatures,
                180L,
                350L,
                12f
        );

        animateEntrance(
                binding.welcomeActions,
                260L,
                350L,
                16f
        );
    }

    private void animateEntrance(
            View view,
            long delay,
            long duration,
            float distanceDp) {

        float density =
                view.getResources()
                        .getDisplayMetrics().density;

        view.setAlpha(0f);

        view.setTranslationY(
                distanceDp * density
        );

        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(duration)
                .setInterpolator(
                        new DecelerateInterpolator()
                )
                .start();
    }

    @Override
    public void onDestroyView() {

        removeSplashLayoutListener();

        if (binding != null) {

            binding.welcomeBrand.animate().cancel();

            binding.welcomeHeadline.animate().cancel();

            binding.welcomeFeatures.animate().cancel();

            binding.welcomeActions.animate().cancel();
        }

        binding = null;

        super.onDestroyView();
    }
}
