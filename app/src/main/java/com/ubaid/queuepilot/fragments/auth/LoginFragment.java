package com.ubaid.queuepilot.fragments.auth;

import com.ubaid.queuepilot.views.AtelierMotion;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.animation.DecelerateInterpolator;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.core.content.ContextCompat;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.fragments.customer.CustomerDashboardController;
import com.ubaid.queuepilot.fragments.staff.StaffDashboardController;
import com.ubaid.queuepilot.fragments.admin.AdminDashboardController;
import com.ubaid.queuepilot.fragments.admin.AnalyticsExportDialog;
import com.ubaid.queuepilot.databinding.FragmentLoginBinding;
import com.ubaid.queuepilot.utils.AuthFormPolicy;
import com.ubaid.queuepilot.utils.InputValidator;
import com.ubaid.queuepilot.viewmodels.AuthViewModel;
import com.ubaid.queuepilot.viewmodels.AuthViewModel.Mode;

/** One navigation destination with four auth screens and a verified-account confirmation. */
public final class LoginFragment extends Fragment {
    private FragmentLoginBinding binding;
    private AuthViewModel model;
    private Mode rendered;
    private CustomerDashboardController customerDashboard;
    private StaffDashboardController staffDashboard;
    private AdminDashboardController adminDashboard;
    private boolean firstResume = true;
    private Bundle pendingWorkspace;

    public LoginFragment() { super(R.layout.fragment_login); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentLoginBinding.bind(view);
        androidx.core.view.ViewCompat.setAccessibilityHeading(binding.tvAuthTitle, true);
        rendered = null;
        if(savedInstanceState!=null)pendingWorkspace=savedInstanceState.getBundle("workspace_navigation");
        model = new ViewModelProvider(this).get(AuthViewModel.class);
        binding.roleCustomer.setOnClickListener(v -> chooseRole("CUSTOMER"));
        binding.roleStaff.setOnClickListener(v -> chooseRole("STAFF"));
        binding.roleAdmin.setOnClickListener(v -> chooseRole("ADMIN"));
        binding.btnBack.setOnClickListener(v -> back());
        binding.authAppearance.setOnClickListener(v ->
                com.ubaid.queuepilot.views.NovaWorkspaceUi.appearance(requireContext()));
        binding.btnPrimary.setOnClickListener(v -> primary());
        binding.btnSecondary.setOnClickListener(v -> confirmExit(this::secondary));
        binding.btnForgot.setOnClickListener(v -> switchMode(Mode.RESET));
        binding.btnSignOut.setOnClickListener(v -> { hideKeyboard(); confirmExit(this::signOut); });
        binding.etPassword.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (binding != null) {
                    binding.passwordLayout.setError(null);
                    updateStrength();
                }
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        binding.etEmail.addTextChangedListener(clearError(binding.emailLayout));
        binding.etConfirm.addTextChangedListener(clearError(binding.confirmationLayout));
        binding.etFullName.addTextChangedListener(clearError(binding.nameLayout));
        binding.etPhone.addTextChangedListener(clearError(binding.phoneLayout));
        binding.etOrganization.addTextChangedListener(clearError(binding.organizationLayout));
        binding.etEmail.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) { primary(); return true; }
            return false;
        });
        binding.etPassword.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) { primary(); return true; }
            return false;
        });
        binding.etConfirm.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) { primary(); return true; }
            return false;
        });
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { back(); }
        });
        model.getState().observe(getViewLifecycleOwner(), this::render);
        Bundle args = getArguments();
        model.initialize(args != null && args.getBoolean("registration_requested", false));
    }

    private TextWatcher clearError(TextInputLayout layout) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { layout.setError(null); }
            @Override public void afterTextChanged(Editable s) { }
        };
    }
    private static void showFieldError(TextInputLayout layout, String message) {
        layout.setError(message);
        layout.getEditText().requestFocus();
        // Focus reveals the editor alone. Wait for Material to measure its error line too.
        androidx.core.view.OneShotPreDrawListener.add(layout, () -> {
            if (layout.hasFocus() && layout.getError() != null && layout.isShown()) {
                layout.requestRectangleOnScreen(
                        new android.graphics.Rect(0, 0, layout.getWidth(), layout.getHeight()), true);
            }
        });
    }

    private static String value(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }
    private void chooseRole(String role) { rendered=null; hideKeyboard(); model.chooseRole(role); }
    private void switchMode(Mode mode) {
        hideKeyboard();
        model.switchMode(mode, value(binding.etEmail));
    }
    private void primary() {
        if (binding == null || model.current() == null || model.current().busy) return;
        Mode mode = model.current().mode;
        if (mode == Mode.LOGIN && model.requestedRole()==null) return;
        if (mode == Mode.VERIFY) { model.refreshVerification(); return; }
        switch (mode) {
            case SESSION: case CUSTOMER: case STAFF: case ADMIN: case BLOCKED:
                model.recheckSession(); return;
            case PROFILE: case EDIT_PROFILE:
                String name = value(binding.etFullName);
                String phone = value(binding.etPhone).trim().replace(" ", "").replace("-", "");
                if (!InputValidator.isValidFullName(name)) {
                    showFieldError(binding.nameLayout, "Enter a valid full name.");
                    return;
                }
                if (!phone.isEmpty() && !InputValidator.isValidPhoneNumber(phone)) {
                    showFieldError(binding.phoneLayout, "Check your phone number or leave it blank.");
                    return;
                }
                hideKeyboard();
                model.saveProfile(name, phone);
                return;
            case ORGANIZATION:
                hideKeyboard(); model.selectOrganization(value(binding.etOrganization)); return;
            default: break;
        }
        String email = value(binding.etEmail).trim();
        String password = value(binding.etPassword);
        String confirmation = value(binding.etConfirm);
        binding.emailLayout.setError(null);
        binding.passwordLayout.setError(null);
        binding.confirmationLayout.setError(null);
        if (!InputValidator.isValidEmail(email)) {
            showFieldError(binding.emailLayout, getString(R.string.auth_invalid_email)); return;
        }
        if (mode == Mode.LOGIN && password.isEmpty()) {
            showFieldError(binding.passwordLayout, getString(R.string.auth_invalid_password)); return;
        }
        if (mode == Mode.REGISTER && !InputValidator.isValidPassword(password)) {
            showFieldError(binding.passwordLayout, getString(R.string.auth_password_policy_error)); return;
        }
        if (mode == Mode.REGISTER && !InputValidator.passwordsMatch(password, confirmation)) {
            showFieldError(binding.confirmationLayout, getString(R.string.auth_password_mismatch)); return;
        }
        hideKeyboard();
        // Never retain passwords in saved state or the ViewModel.
        binding.etPassword.setText("");
        binding.etConfirm.setText("");
        model.submit(email, password, confirmation);
    }
    private void secondary() {
        if (model.current() == null || model.current().busy) return;
        switch (model.current().mode) {
            case LOGIN: switchMode(Mode.REGISTER); break;
            case REGISTER:
            case RESET: switchMode(Mode.LOGIN); break;
            case VERIFY: model.resendVerification(); break;
            case CUSTOMER: model.editProfile(); break;
            case EDIT_PROFILE: model.recheckSession(); break;
            case STAFF: case ADMIN: model.changeOrganization(); break;
            default: break;
        }
    }
    private void confirmExit(Runnable leave) {
        if (model.current() == null || model.current().busy) return;
        Mode mode = model.current().mode;
        boolean profile = mode == Mode.EDIT_PROFILE || mode == Mode.PROFILE;
        boolean dirty = profile && (!value(binding.etFullName).equals(model.profileName())
                || !value(binding.etPhone).equals(model.profilePhone()));
        dirty |= mode == Mode.REGISTER && (!value(binding.etPassword).isEmpty()
                || !value(binding.etConfirm).isEmpty());
        if (!dirty) {
            leave.run();
            return;
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Discard changes?")
                .setMessage("Your unsaved entries will be lost.")
                .setNegativeButton("Keep editing", null)
                .setPositiveButton("Discard", (dialog, which) -> {
                    if (binding != null && model.current().mode == mode) leave.run();
                }).show();
    }

    private void back() {
        confirmExit(this::navigateBack);
    }

    private void navigateBack() {
        if (model.current() == null) return;
        if (model.current().busy) {
            android.widget.Toast.makeText(requireContext(), R.string.auth_busy_back, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        Mode mode = model.current().mode;
        if (mode == Mode.CUSTOMER && customerDashboard != null && customerDashboard.handleBack()) return;
        if (mode == Mode.STAFF && staffDashboard != null && staffDashboard.handleBack()) return;
        if (mode == Mode.ADMIN && adminDashboard != null && adminDashboard.handleBack()) return;
        if (mode == Mode.RESET || mode == Mode.REGISTER) switchMode(Mode.LOGIN);
        else if (mode == Mode.EDIT_PROFILE) model.recheckSession();
        else if (mode == Mode.LOGIN && model.requestedRole()!=null && !model.hasSession()) model.clearRole();
        else if (model.hasSession()) requireActivity().finish();
        else returnToWelcome();
    }
    private void returnToWelcome() {
        hideKeyboard();
        NavHostFragment.findNavController(this).popBackStack();
    }
    private void hideKeyboard() {
        if (binding == null) return;
        InputMethodManager keyboard = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(binding.getRoot().getWindowToken(), 0);
        binding.etEmail.clearFocus(); binding.etPassword.clearFocus(); binding.etConfirm.clearFocus();
        binding.etFullName.clearFocus(); binding.etPhone.clearFocus(); binding.etOrganization.clearFocus();
    }
    private void updateStrength() {
        int score = AuthFormPolicy.passwordScore(value(binding.etPassword));
        binding.passwordProgress.setProgressCompat(score, true);
        binding.tvStrength.setText(getString(R.string.auth_strength, score));
    }
    private static void visible(View v, boolean show) { v.setVisibility(show ? View.VISIBLE : View.GONE); }
    private void render(AuthViewModel.State state) {
        if (binding == null || state == null) return;
        Mode mode = state.mode;
        // A child DialogFragment can outlive the dashboard during an external picker.
        Fragment export = getChildFragmentManager().findFragmentByTag(AnalyticsExportDialog.TAG);
        if (export instanceof AnalyticsExportDialog) {
            boolean checking = !state.error && model.hasSession()
                    && (((mode == Mode.VERIFY || mode == Mode.SESSION) && state.busy)
                    || (mode == Mode.ORGANIZATION && !model.selectedOrganization().isEmpty()));
            boolean admin = mode == Mode.ADMIN && !state.error && !state.busy;
            ((AnalyticsExportDialog) export).updateAccess(checking, admin, model.selectedOrganization());
        }
        if (mode == Mode.CUSTOMER && !state.busy && !state.error) {
            closeAdminDashboard();
            closeStaffDashboard();
            rendered = null;
            visible(binding.authScroll, false);
            visible(binding.customerDashboardHost, true);
            if (customerDashboard == null) {
                customerDashboard = new CustomerDashboardController(this, binding.customerDashboardHost,
                        model.profileName(), model::editProfile, this::signOut, model::recheckSession);
                customerDashboard.restore(pendingWorkspace); pendingWorkspace=null;
            }
            if (consumeInboxRequest()) customerDashboard.inbox();
            return;
        }
        if (mode == Mode.STAFF && !state.busy && !state.error) {
            closeAdminDashboard();
            closeCustomerDashboard();
            rendered = null;
            visible(binding.authScroll, false);
            visible(binding.customerDashboardHost, true);
            if (staffDashboard == null) {
                staffDashboard = new StaffDashboardController(this, binding.customerDashboardHost,
                        model.profileName(), model.selectedOrganization(), model::changeOrganization,
                        this::signOut, model::recheckSession, model::editProfile);
                staffDashboard.restore(pendingWorkspace); pendingWorkspace=null;
            }
            if (consumeInboxRequest()) staffDashboard.inbox();
            return;
        }
        if (mode == Mode.ADMIN && !state.busy && !state.error) {
            closeStaffDashboard();
            closeCustomerDashboard();
            rendered = null;
            visible(binding.authScroll, false);
            visible(binding.customerDashboardHost, true);
            if (adminDashboard == null) {
                adminDashboard = new AdminDashboardController(this, binding.customerDashboardHost,
                        model.profileName(), model.selectedOrganization(), model::changeOrganization,
                        this::signOut, model::recheckSession, model::editProfile);
                adminDashboard.restore(pendingWorkspace); pendingWorkspace=null;
            }
            if (consumeInboxRequest()) adminDashboard.inbox();
            return;
        }
        if (model.hasSession() && (mode==Mode.SESSION||mode==Mode.VERIFY||mode==Mode.EDIT_PROFILE)) rememberWorkspace();
        else if(mode==Mode.LOGIN || mode==Mode.BLOCKED || (mode==Mode.ORGANIZATION && model.selectedOrganization().isEmpty()))pendingWorkspace=null;
        closeAdminDashboard();
        closeStaffDashboard();
        closeCustomerDashboard();
        visible(binding.customerDashboardHost, false);
        visible(binding.authScroll, true);
        boolean changed = rendered != mode;
        boolean picker = mode == Mode.LOGIN && model.requestedRole() == null && !model.hasSession();
        boolean form = mode == Mode.LOGIN || mode == Mode.REGISTER || mode == Mode.RESET;
        boolean register = mode == Mode.REGISTER;
        boolean verify = mode == Mode.VERIFY;
        boolean profileForm = mode == Mode.PROFILE || mode == Mode.EDIT_PROFILE;
        boolean organizationForm = mode == Mode.ORGANIZATION;
        boolean signedInScreen = !form;
        if (changed) {
            rendered = mode;
            binding.etEmail.setText(form ? state.email : "");
            binding.etFullName.setText(mode == Mode.EDIT_PROFILE ? model.profileName() : "");
            binding.etPhone.setText(mode == Mode.EDIT_PROFILE ? model.profilePhone() : "");
            binding.etOrganization.setText(organizationForm ? model.selectedOrganization() : "");
            binding.nameLayout.setError(null); binding.phoneLayout.setError(null); binding.organizationLayout.setError(null);
            binding.etPassword.setText(""); binding.etConfirm.setText("");
            binding.emailLayout.setError(null); binding.passwordLayout.setError(null); binding.confirmationLayout.setError(null);
            binding.etEmail.setImeOptions(mode == Mode.RESET ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_NEXT);
            binding.etPassword.setImeOptions(register ? EditorInfo.IME_ACTION_NEXT : EditorInfo.IME_ACTION_DONE);
            if (Build.VERSION.SDK_INT >= 26) binding.etPassword.setAutofillHints(register ? "newPassword" : "password");
            switch (mode) {
                case LOGIN: labels(R.string.auth_login_title, R.string.auth_login_subtitle, R.string.auth_sign_in, R.string.auth_new_account); break;
                case REGISTER: labels(R.string.auth_register_title, R.string.auth_register_subtitle, R.string.auth_create, R.string.auth_existing); break;
                case RESET: labels(R.string.auth_reset_title, R.string.auth_reset_subtitle, R.string.auth_send_reset, R.string.auth_return_login); break;
                case VERIFY: labels(R.string.auth_verify_title, R.string.auth_verify_subtitle, R.string.auth_check, R.string.auth_resend); break;
                case SESSION: labels(R.string.onboard_session_title, R.string.onboard_session_subtitle, R.string.onboard_retry, R.string.auth_sign_out); break;
                case PROFILE: labels(R.string.onboard_profile_title, R.string.onboard_profile_subtitle, R.string.onboard_save, R.string.auth_sign_out); break;
                case EDIT_PROFILE: labels(R.string.onboard_edit_title, R.string.onboard_edit_subtitle, R.string.onboard_save, R.string.onboard_cancel); break;
                case ORGANIZATION: labels(R.string.onboard_org_title, R.string.onboard_org_subtitle, R.string.onboard_continue, R.string.auth_sign_out); break;
                case CUSTOMER: labels(R.string.onboard_customer_title, R.string.onboard_ready_subtitle, R.string.onboard_refresh, R.string.onboard_edit_title); break;
                case STAFF: labels(R.string.onboard_staff_title, R.string.onboard_ready_subtitle, R.string.onboard_refresh, R.string.onboard_change_org); break;
                case ADMIN: labels(R.string.onboard_admin_title, R.string.onboard_ready_subtitle, R.string.onboard_refresh, R.string.onboard_change_org); break;
                case BLOCKED: labels(R.string.onboard_blocked_title, R.string.onboard_blocked_subtitle, R.string.onboard_retry, R.string.auth_sign_out); break;
            }
            if (AtelierMotion.enabled(binding.getRoot())) {
                binding.authContent.animate().cancel();
                binding.authContent.setAlpha(0.7f);
                binding.authContent.animate().alpha(1f).setDuration(180).setInterpolator(new DecelerateInterpolator()).start();
            }
            binding.authScroll.smoothScrollTo(0, 0);
        }
        visible(binding.rolePicker, picker);
        if (picker) { binding.tvAuthTitle.setText(com.ubaid.queuepilot.R.string.qa_message_choose_your_workspace); binding.tvAuthSubtitle.setText(com.ubaid.queuepilot.R.string.qa_message_select_the_role_for_your_authorized_account); }
        else if(mode==Mode.LOGIN) { binding.tvAuthTitle.setText(R.string.auth_login_title);
            String role = "ADMIN".equals(model.requestedRole()) ? "Administrator" :
                    "STAFF".equals(model.requestedRole()) ? "Staff" : "Customer";
            binding.tvAuthSubtitle.setText(getString(R.string.atelier_role_sign_in, role)); }
        // A returning verified session also passes through VERIFY while the token
        // refreshes. Do not instruct the owner to open an email until it resolves.
        if (verify) {
            binding.tvAuthTitle.setText(state.busy ? R.string.onboard_session_title : R.string.auth_verify_title);
            binding.tvAuthSubtitle.setText(state.busy ? R.string.onboard_session_subtitle : R.string.auth_verify_subtitle);
        }
        visible(binding.btnPrimary,!picker && !(verify && state.busy));
        visible(binding.authForm, form && !picker);
        visible(binding.profileForm, profileForm);
        visible(binding.organizationLayout, organizationForm);
        visible(binding.passwordLayout, mode == Mode.LOGIN || register);
        visible(binding.passwordChecklist, register);
        visible(binding.confirmationLayout, register);
        visible(binding.btnForgot, mode == Mode.LOGIN && !picker);
        visible(binding.btnSecondary, !picker && ((form && (mode != Mode.LOGIN || "CUSTOMER".equals(model.requestedRole()))) || (verify && !state.busy) || mode == Mode.EDIT_PROFILE));
        visible(binding.btnSignOut, signedInScreen);
        visible(binding.tvAccountEmail, signedInScreen);
        binding.tvAccountEmail.setText(state.email);
        visible(binding.loadingRow, state.busy);
        visible(binding.tvMessage, state.message != null && !state.message.isEmpty());
        binding.tvMessage.setText(state.message);
        binding.tvMessage.setTextColor(ContextCompat.getColor(requireContext(),
                state.error ? R.color.nova_error : R.color.nova_on_surface));
        binding.emailLayout.setEnabled(!state.busy);
        binding.passwordLayout.setEnabled(!state.busy);
        binding.confirmationLayout.setEnabled(!state.busy);
        binding.nameLayout.setEnabled(!state.busy);
        binding.phoneLayout.setEnabled(!state.busy);
        binding.organizationLayout.setEnabled(!state.busy);
        binding.btnPrimary.setEnabled(!state.busy);
        binding.btnSecondary.setEnabled(!state.busy);
        binding.btnForgot.setEnabled(!state.busy);
        binding.btnSignOut.setEnabled(!state.busy);
        binding.btnBack.setEnabled(!state.busy);
        updateStrength();
    }
    private void labels(int title, int subtitle, int primary, int secondary) {
        binding.tvAuthTitle.setText(title); binding.tvAuthSubtitle.setText(subtitle);
        binding.btnPrimary.setText(primary); binding.btnSecondary.setText(secondary);
    }
    @Override public void onResume() {
        super.onResume();
        if (firstResume) firstResume = false;
        else if (model != null && !com.ubaid.queuepilot.fragments.shared.PassScannerDialogs.consumeCameraReturn(this)) model.onForeground();
    }
    private boolean consumeInboxRequest() {
        android.content.Intent intent = requireActivity().getIntent();
        if (intent == null || !intent.getBooleanExtra("queue_inbox", false)) return false;
        intent.removeExtra("queue_inbox");
        return true;
    }

    private void rememberWorkspace() {
        if(customerDashboard!=null)pendingWorkspace=customerDashboard.snapshot();
        else if(staffDashboard!=null)pendingWorkspace=staffDashboard.snapshot();
        else if(adminDashboard!=null)pendingWorkspace=adminDashboard.snapshot();
    }
    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        rememberWorkspace(); if(pendingWorkspace!=null)state.putBundle("workspace_navigation",pendingWorkspace); super.onSaveInstanceState(state);
    }
    private void signOut() {
        pendingWorkspace=null;
        consumeInboxRequest();
        closeCustomerDashboard(); closeStaffDashboard(); closeAdminDashboard();
        model.signOut();
    }
    private void closeCustomerDashboard() {
        if (customerDashboard != null) { customerDashboard.close(); customerDashboard = null; }
    }
    private void closeStaffDashboard() {
        if (staffDashboard != null) { staffDashboard.close(); staffDashboard = null; }
    }
    private void closeAdminDashboard() {
        if (adminDashboard != null) { adminDashboard.close(); adminDashboard = null; }
    }
    @Override public void onDestroyView() {
        closeAdminDashboard();
        closeStaffDashboard();
        closeCustomerDashboard();
        if (binding != null) binding.authContent.animate().cancel();
        binding = null; super.onDestroyView();
    }
}
