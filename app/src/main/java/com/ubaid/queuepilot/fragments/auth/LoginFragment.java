package com.ubaid.queuepilot.fragments.auth;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.databinding.FragmentLoginBinding;

public class LoginFragment extends Fragment {

    public LoginFragment() {
        super(R.layout.fragment_login);
    }

    @Override
    public void onViewCreated(@NonNull View view,
                              @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        FragmentLoginBinding binding =
                FragmentLoginBinding.bind(view);

        binding.btnBack.setOnClickListener(v ->
                NavHostFragment.findNavController(this)
                        .popBackStack()
        );
    }
}
