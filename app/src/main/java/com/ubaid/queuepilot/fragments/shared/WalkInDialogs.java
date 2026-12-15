package com.ubaid.queuepilot.fragments.shared;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.PassPolicy;
import java.util.function.BooleanSupplier;
public final class WalkInDialogs {
    private final Fragment owner;private final WalkInRepository repo=new WalkInRepository();private AlertDialog dialog;
    public WalkInDialogs(Fragment owner){this.owner=owner;}
    public void close(){if(dialog!=null){dialog.dismiss();dialog=null;}}
    public void issue(String org,String service,String queue,BooleanSupplier valid,Runnable refresh){
        close();if(!valid.getAsBoolean())return;
        View form=owner.getLayoutInflater().inflate(R.layout.dialog_walk_in,null,false);
        Spinner types=form.findViewById(R.id.walk_in_type);EditText reg=form.findViewById(R.id.walk_in_registration);TextView error=form.findViewById(R.id.walk_in_error);
        String[] options={"CAR","MOTORCYCLE","SUV","VAN","PICKUP","OTHER"};ArrayAdapter<String> adapter=new ArrayAdapter<>(owner.requireContext(),android.R.layout.simple_spinner_item,options);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);types.setAdapter(adapter);
        AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Register walk-in").setMessage("Guest vehicle only. No customer account is created. Confirm the vehicle is present before issuing a token.").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Issue token",null).create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
        d.getButton(-1).setOnClickListener(v->{if(!valid.getAsBoolean()||dialog!=d)return;String type=String.valueOf(types.getSelectedItem()),registration=reg.getText().toString();try{PassPolicy.label(type,registration);}catch(IllegalArgumentException e){error.setVisibility(View.VISIBLE);error.setText(com.ubaid.queuepilot.R.string.qa_message_enter_a_valid_registration_number);return;}
            d.setCancelable(false);d.setCanceledOnTouchOutside(false);d.getButton(-1).setEnabled(false);d.getButton(-2).setEnabled(false);d.getButton(-1).setText(com.ubaid.queuepilot.R.string.qa_message_working);types.setEnabled(false);reg.setEnabled(false);
            repo.issue(org,service,queue,type,registration).addOnCompleteListener(done->{if(dialog!=d||!valid.getAsBoolean())return;RepositoryResult<String> r=done.isSuccessful()?done.getResult():null;d.dismiss();Toast.makeText(owner.requireContext(),r!=null&&r.isSuccess()?"Walk-in token issued. Open its token card to show the QR pass.":(r==null?"Not confirmed. Refresh before retrying.":r.getMessage()+" Refresh before retrying."),Toast.LENGTH_LONG).show();refresh.run();});
        });
    }
}
