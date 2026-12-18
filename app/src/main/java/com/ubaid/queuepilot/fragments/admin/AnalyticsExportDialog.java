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

import java.util.Objects;

/** Storage Access Framework: user selects the CSV destination; no storage permission. */
public final class AnalyticsExportDialog extends DialogFragment {
    public static final String TAG = "analytics-export";
    private boolean ready;
    private volatile boolean revoked;

    public void updateAccess(boolean checking, boolean administrator, String organization) {
        if (revoked) return;
        ready = !checking && administrator && authorized()
                && Objects.equals(requireArguments().getString("org"), organization);
        if (!checking && !ready) {
            revoked = true;
            dismissAllowingStateLoss();
            return;
        }
        bindPicker();
    }

    public static AnalyticsExportDialog create(String csv,String uid,String org,String service){AnalyticsExportDialog d=new AnalyticsExportDialog();Bundle b=new Bundle();b.putString("csv",csv);b.putString("uid",uid);b.putString("org",org);b.putString("service",service);d.setArguments(b);d.ready=true;return d;}
    private boolean authorized(){return getArguments()!=null && getArguments().getString("uid")!=null && Objects.equals(getArguments().getString("uid"),FirebaseManager.getInstance().getCurrentUserId());}
    private final ActivityResultLauncher<String> createFile=registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"),this::save);
    @NonNull @Override public Dialog onCreateDialog(Bundle state){
        return new MaterialAlertDialogBuilder(requireContext()).setTitle("Export business report").setMessage("Save aggregate statistics as CSV. No customer names, vehicle details or token identifiers are included.").setNegativeButton("Cancel",(d,w)->dismiss()).setPositiveButton("Choose location",null).create();
    }
    @Override public void onStart() {
        super.onStart();
        bindPicker();
    }

    private void bindPicker() {
        if (!(getDialog() instanceof androidx.appcompat.app.AlertDialog)) return;
        android.widget.Button button = ((androidx.appcompat.app.AlertDialog) getDialog())
                .getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE);
        if (button == null) return;
        button.setEnabled(ready && !revoked);
        button.setOnClickListener(v -> {
            if (ready && !revoked && authorized()) createFile.launch("QueueNova-business-report.csv");
            else dismissAllowingStateLoss();
        });
    }
    private void save(Uri uri){if(uri==null||!isAdded()||revoked)return;if(!authorized()){Toast.makeText(requireContext(),"Account changed. Export cancelled.",Toast.LENGTH_SHORT).show();dismissAllowingStateLoss();return;}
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
                    if (revoked || !task.isSuccessful() || task.getResult().getMetadata().isFromCache()
                            || !account.equals(FirebaseManager.getInstance().getCurrentUserId())) return false;
                    return ReportWriter.save(() -> resolver.openOutputStream(uri, "wt"), report);
                }).addOnCompleteListener(done -> {
                    if (!isAdded()) return;
                    boolean saved = done.isSuccessful() && Boolean.TRUE.equals(done.getResult());
                    Toast.makeText(requireContext(), saved ? "CSV report saved" :
                            "Report unavailable. Check your access and destination.", Toast.LENGTH_LONG).show();
                    dismissAllowingStateLoss();
                });
    }
}
