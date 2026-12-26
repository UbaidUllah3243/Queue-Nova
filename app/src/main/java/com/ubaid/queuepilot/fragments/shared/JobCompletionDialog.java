package com.ubaid.queuepilot.fragments.shared;

import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.repositories.RepositoryResult;
import java.util.function.BiFunction;

/** Collects completion details before the repository commits a job and its history atomically. */
final class JobCompletionDialog {
    private JobCompletionDialog() {}
    static AlertDialog show(Fragment owner, String vehicle,
            BiFunction<String,Long,Task<RepositoryResult<Void>>> operation, Runnable refresh) {
        View content=owner.getLayoutInflater().inflate(R.layout.dialog_complete_job,null,false);
        EditText odometer=content.findViewById(R.id.jobOdometer);
        EditText notes=content.findViewById(R.id.jobNotes);
        AlertDialog dialog=new MaterialAlertDialogBuilder(owner.requireContext())
                .setTitle("Complete service").setMessage(vehicle).setView(content)
                .setNegativeButton("Cancel",null).setPositiveButton("Complete",null).create();
        dialog.show();
        dialog.getButton(-1).setOnClickListener(v -> {
            String km=odometer.getText().toString().trim();
            Long value=null;
            if(!km.isEmpty()){
                try { value=Long.valueOf(km); if(!com.ubaid.queuepilot.utils.JobCompletionPolicy.valid("",value))throw new NumberFormatException(); }
                catch(NumberFormatException e){odometer.setError("Enter 0–10,000,000 km");return;}
            }
            dialog.setCancelable(false);
            dialog.getButton(-1).setEnabled(false);dialog.getButton(-2).setEnabled(false);
            dialog.getButton(-1).setText(R.string.job_saving);
            operation.apply(notes.getText().toString().trim(),value).addOnCompleteListener(done -> {
                if(!dialog.isShowing()||!owner.isAdded()||owner.getView()==null)return;
                RepositoryResult<Void> result=done.isSuccessful()?done.getResult():null;
                dialog.dismiss();
                Toast.makeText(owner.requireContext(),result!=null&&result.isSuccess()?"Service completed":
                        result==null?"Unable to confirm. Refresh and retry.":result.getMessage(),Toast.LENGTH_LONG).show();
                refresh.run();
            });
        });
        return dialog;
    }
}
