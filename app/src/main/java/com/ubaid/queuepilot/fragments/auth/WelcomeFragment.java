
package com.ubaid.queuepilot.fragments.auth;

import android.animation.ValueAnimator;
import android.graphics.Typeface;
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
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.color.MaterialColors;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.databinding.FragmentWelcomeBinding;

public class WelcomeFragment extends Fragment {

    private FragmentWelcomeBinding binding;

    private ViewTreeObserver.OnPreDrawListener
            splashPreDrawListener;

    public WelcomeFragment() {
        super(R.layout.fragment_welcome);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        binding = FragmentWelcomeBinding.bind(view);

        applyTypography();

        applyBrandWordmark();

        configureButtons();

        if (savedInstanceState == null) {

            // Hide the entire Welcome content immediately.
            // INVISIBLE preserves the layout measurements.

            binding.welcomeContent.setVisibility(
                    View.INVISIBLE
            );

            waitForSplashCompletion(view);

        } else {

            binding.welcomeContent.setVisibility(
                    View.VISIBLE
            );
        }
    }

    private void applyTypography() {

        Typeface boldFont = ResourcesCompat.getFont(
                requireContext(),
                R.font.plus_jakarta_bold
        );

        Typeface regularFont = ResourcesCompat.getFont(
                requireContext(),
                R.font.plus_jakarta_regular
        );

        Typeface semiboldFont = ResourcesCompat.getFont(
                requireContext(),
                R.font.plus_jakarta_semibold
        );

        if (boldFont != null) {

            binding.tvWelcomeBrand.setTypeface(
                    boldFont
            );

            binding.tvWelcomeHeadlineFirst.setTypeface(
                    boldFont
            );

            binding.tvWelcomeHeadlineSecond.setTypeface(
                    boldFont
            );
        }

        if (regularFont != null) {

            binding.tvWelcomeDescription.setTypeface(
                    regularFont
            );
        }

        if (semiboldFont != null) {

            binding.btnContinue.setTypeface(
                    semiboldFont
            );

            binding.btnSignIn.setTypeface(
                    semiboldFont
            );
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

        navController.navigate(
                R.id.action_welcome_to_login,
                arguments
        );
    }

    private void waitForSplashCompletion(View rootView) {

        splashPreDrawListener = () -> {

            if (binding == null || !isAdded()) {

                removeSplashListener();

                return true;
            }

            View splashOverlay =
                    requireActivity().findViewById(
                            R.id.splashContainer
                    );

            // Keep the Welcome content hidden
            // while the custom splash overlay exists.

            if (splashOverlay != null) {

                return true;
            }

            // Splash overlay has been removed.

            removeSplashListener();

            revealWelcomeScreen();

            return true;
        };

        rootView.getViewTreeObserver()
                .addOnPreDrawListener(
                        splashPreDrawListener
                );
    }

    private void removeSplashListener() {

        if (binding != null
                && splashPreDrawListener != null) {

            ViewTreeObserver observer =
                    binding.getRoot().getViewTreeObserver();

            if (observer.isAlive()) {

                observer.removeOnPreDrawListener(
                        splashPreDrawListener
                );
            }
        }

        splashPreDrawListener = null;
    }

    private void revealWelcomeScreen() {

        if (binding == null) {

            return;
        }

        // Respect Android's animation settings.

        if (Build.VERSION.SDK_INT
                >= Build.VERSION_CODES.O
                && !ValueAnimator.areAnimatorsEnabled()) {

            binding.welcomeContent.setVisibility(
                    View.VISIBLE
            );

            return;
        }

        // Prepare all animation states BEFORE
        // making the Welcome content visible.

        prepareEntrance(
                binding.welcomeBrand,
                12f
        );

        prepareEntrance(
                binding.welcomeHeadline,
                16f
        );

        prepareEntrance(
                binding.welcomeFeatures,
                10f
        );

        prepareEntrance(
                binding.welcomeActions,
                12f
        );

        binding.welcomeContent.setVisibility(
                View.VISIBLE
        );

        animateEntrance(
                binding.welcomeBrand,
                0L,
                300L
        );

        animateEntrance(
                binding.welcomeHeadline,
                70L,
                350L
        );

        animateEntrance(
                binding.welcomeFeatures,
                140L,
                300L
        );

        animateEntrance(
                binding.welcomeActions,
                200L,
                350L
        );
    }

    private void prepareEntrance(
            View view,
            float distanceDp) {

        float density = view.getResources()
                .getDisplayMetrics().density;

        view.setAlpha(0f);

        view.setTranslationY(
                distanceDp * density
        );
    }

    private void animateEntrance(
            View view,
            long delay,
            long duration) {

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

        removeSplashListener();

        if (binding != null) {

            binding.welcomeBrand.animate().cancel();

            binding.welcomeHeadline.animate().cancel();

            binding.welcomeFeatures.animate().cancel();

            binding.welcomeActions.animate().cancel();
        }

        binding = null;

        super.onDestroyView();
    }
    @Override
    public void onResume() {
        super.onResume();
        SessionResume.openIfSignedIn(this);
    }
}
