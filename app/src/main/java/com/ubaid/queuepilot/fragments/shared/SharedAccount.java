package com.ubaid.queuepilot.fragments.shared;

import com.ubaid.queuepilot.R;
import android.view.View;
import android.widget.LinearLayout;
import androidx.fragment.app.Fragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;
import com.ubaid.queuepilot.databinding.ItemDashboardCardBinding;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.repositories.UserRepository;
import com.ubaid.queuepilot.repositories.AuthRepository;
import com.ubaid.queuepilot.views.NovaWorkspaceUi;
import java.util.function.BooleanSupplier;

public final class SharedAccount {
    private SharedAccount() {}
    private static String text(String s){return s==null||s.trim().isEmpty()?"Not provided":s;}
    public static void details(Fragment owner,LinearLayout parent,String uid,BooleanSupplier valid){
        ItemDashboardCardBinding b=ItemDashboardCardBinding.inflate(owner.getLayoutInflater(),parent,false);
        b.cardEyebrow.setText(com.ubaid.queuepilot.R.string.qa_message_account);b.cardTitle.setText(com.ubaid.queuepilot.R.string.qa_message_account_details);b.cardBody.setText(com.ubaid.queuepilot.R.string.qa_message_loading_profile);NovaWorkspaceUi.style(b,"ACCOUNT","Account details");parent.addView(b.getRoot());
        new UserRepository().getMyProfile().addOnCompleteListener(t->{if(!valid.getAsBoolean())return;
            b.cardProgress.setVisibility(View.GONE);
            if(!t.isSuccessful()||t.getResult()==null||!t.getResult().isSuccess()||t.getResult().getData()==null||!uid.equals(t.getResult().getData().getUid())){b.cardBody.setText(com.ubaid.queuepilot.R.string.qa_message_account_details_unavailable_refresh_to_retry);return;}
            com.ubaid.queuepilot.models.UserModel u=t.getResult().getData();
            b.cardBody.setText(b.cardBody.getResources().getString(R.string.workspace_account_details,
                        text(u.getFullName()), text(u.getEmail()), text(u.getPhoneNumber()), text(u.getRole())));
        });
    }
    public static void resetPassword(Fragment owner,String uid,BooleanSupplier valid){
        if(!valid.getAsBoolean())return;FirebaseUser u=FirebaseManager.getInstance().getCurrentUser();View anchor=owner.getView();
        if(u==null||!uid.equals(u.getUid())||u.getEmail()==null||anchor==null)return;
        final String email=u.getEmail();new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Reset password?").setMessage("Send a password reset link to "+email+"?").setNegativeButton("Cancel",null).setPositiveButton("Send email",(d,w)->{
            if(!valid.getAsBoolean())return;new AuthRepository().sendPasswordReset(email).addOnCompleteListener(t->{if(!valid.getAsBoolean())return;boolean ok=t.isSuccessful()&&t.getResult()!=null&&t.getResult().isSuccess();Snackbar.make(anchor,ok?"Password reset email requested. Check your inbox.":"Unable to request password reset. Try again.",Snackbar.LENGTH_LONG).show();});
        }).show();
    }
}
