package com.ubaid.queuepilot.fragments.admin;
import android.app.Dialog;
import android.os.Bundle;
import android.net.Uri;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Storage Access Framework: user selects the CSV destination; no storage permission. */
public final class AnalyticsExportDialog extends DialogFragment {
    public static AnalyticsExportDialog create(String csv,String uid){AnalyticsExportDialog d=new AnalyticsExportDialog();Bundle b=new Bundle();b.putString("csv",csv);b.putString("uid",uid);d.setArguments(b);return d;}
    private boolean authorized(){return getArguments()!=null && getArguments().getString("uid")!=null && Objects.equals(getArguments().getString("uid"),FirebaseManager.getInstance().getCurrentUserId());}
    private final ActivityResultLauncher<String> createFile=registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"),this::save);
    @NonNull @Override public Dialog onCreateDialog(Bundle state){
        return new MaterialAlertDialogBuilder(requireContext()).setTitle("Export business report").setMessage("Save aggregate statistics as CSV. No customer names, vehicle details or token identifiers are included.").setNegativeButton("Cancel",(d,w)->dismiss()).setPositiveButton("Choose location",null).create();
    }
    @Override public void onStart(){super.onStart();androidx.appcompat.app.AlertDialog d=(androidx.appcompat.app.AlertDialog)getDialog();if(d!=null)d.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{if(authorized())createFile.launch("QueueNova-business-report.csv");else dismiss();});}
    private void save(Uri uri){if(uri==null||!isAdded())return;if(!authorized()){Toast.makeText(requireContext(),"Account changed. Export cancelled.",Toast.LENGTH_SHORT).show();dismissAllowingStateLoss();return;}
        try(OutputStream stream=requireContext().getContentResolver().openOutputStream(uri,"wt")){if(stream==null)throw new java.io.IOException("No output");stream.write(requireArguments().getString("csv","").getBytes(StandardCharsets.UTF_8));Toast.makeText(requireContext(),"CSV report saved",Toast.LENGTH_SHORT).show();dismissAllowingStateLoss();}catch(Exception e){Toast.makeText(requireContext(),"Could not save report. Choose another location.",Toast.LENGTH_LONG).show();}
    }
}
