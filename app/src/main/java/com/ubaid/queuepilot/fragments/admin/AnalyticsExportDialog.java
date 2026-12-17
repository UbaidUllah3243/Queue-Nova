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
    public static AnalyticsExportDialog create(String csv,String uid,String org,String service){AnalyticsExportDialog d=new AnalyticsExportDialog();Bundle b=new Bundle();b.putString("csv",csv);b.putString("uid",uid);b.putString("org",org);b.putString("service",service);d.setArguments(b);return d;}
    private boolean authorized(){return getArguments()!=null && getArguments().getString("uid")!=null && Objects.equals(getArguments().getString("uid"),FirebaseManager.getInstance().getCurrentUserId());}
    private final ActivityResultLauncher<String> createFile=registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"),this::save);
    @NonNull @Override public Dialog onCreateDialog(Bundle state){
        return new MaterialAlertDialogBuilder(requireContext()).setTitle("Export business report").setMessage("Save aggregate statistics as CSV. No customer names, vehicle details or token identifiers are included.").setNegativeButton("Cancel",(d,w)->dismiss()).setPositiveButton("Choose location",null).create();
    }
    @Override public void onStart(){super.onStart();androidx.appcompat.app.AlertDialog d=(androidx.appcompat.app.AlertDialog)getDialog();if(d!=null)d.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{if(authorized())createFile.launch("QueueNova-business-report.csv");else dismiss();});}
    private void save(Uri uri){if(uri==null||!isAdded())return;if(!authorized()){Toast.makeText(requireContext(),"Account changed. Export cancelled.",Toast.LENGTH_SHORT).show();dismissAllowingStateLoss();return;}
        // The account or its center membership may change while the document picker is open.
        String org = requireArguments().getString("org");
        String service = requireArguments().getString("service");
        String csv = requireArguments().getString("csv");
        if (service != null && !service.matches("[A-Za-z0-9][A-Za-z0-9_~.-]{0,200}")) {
            dismissAllowingStateLoss();
            return;
        }
        String report = csv + "Service filter," + (service == null ? "All" : service) + "\r\n";
        String account = requireArguments().getString("uid");
        android.content.ContentResolver resolver = requireContext().getContentResolver();
        // Reading one's own membership is permitted even after a role change.
        // This bounded server query requires an active center, admin profile and current membership.
        FirebaseManager.getInstance().getFirestore().collection("audit_logs")
                .whereEqualTo("organizationId", org).limit(1)
                .get(com.google.firebase.firestore.Source.SERVER)
                .continueWith(java.util.concurrent.ForkJoinPool.commonPool(), task -> {
                    if (!task.isSuccessful() || task.getResult().getMetadata().isFromCache()
                            || !account.equals(FirebaseManager.getInstance().getCurrentUserId())) return false;
                    try (OutputStream stream = resolver.openOutputStream(uri, "wt")) {
                        if (stream == null) return false;
                        stream.write(report.getBytes(StandardCharsets.UTF_8));
                        return true;
                    }
                }).addOnCompleteListener(done -> {
                    if (!isAdded()) return;
                    boolean saved = done.isSuccessful() && Boolean.TRUE.equals(done.getResult());
                    Toast.makeText(requireContext(), saved ? "CSV report saved" :
                            "Report unavailable. Check your access and destination.", Toast.LENGTH_LONG).show();
                    dismissAllowingStateLoss();
                });
    }
}
