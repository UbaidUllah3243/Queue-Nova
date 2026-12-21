package com.ubaid.queuepilot.fragments.admin;

import com.ubaid.queuepilot.R;
import android.content.Context;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Edits are scoped to the displayed revision. Only trusted commands can mutate records. */
final class OperationsEditor {
    private final Context context;
    private final BayManagementRepository commands = new BayManagementRepository();
    private AlertDialog dialog;

    OperationsEditor(Context context) { this.context = context; }

    void close() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    void member(String org, MembershipModel member, List<ServiceModel> services,
                BooleanSupplier valid, Runnable reload) {
        close();
        LinearLayout form = new LinearLayout(context);
        form.setOrientation(LinearLayout.VERTICAL);
        int inset = Math.round(20 * context.getResources().getDisplayMetrics().density);
        form.setPadding(inset, 0, inset, 0);
        EditText uid = new EditText(context);
        uid.setSingleLine(true);
        uid.setId(android.view.View.generateViewId());
        uid.setMinHeight(context.getResources().getDimensionPixelSize(R.dimen.touch_target_min));
        android.widget.TextView accountLabel = new android.widget.TextView(context);
        accountLabel.setLabelFor(uid.getId());
        accountLabel.setText(R.string.workspace_staff_id);
        form.addView(accountLabel);
        uid.setSaveEnabled(false);
        if (member != null) {
            uid.setText(member.getUserId());
            uid.setEnabled(false);
        }
        form.addView(uid);
        MaterialSwitch enabled = new MaterialSwitch(context);
        enabled.setText(R.string.workspace_membership);
        enabled.setChecked(member == null || Boolean.TRUE.equals(member.getIsActive()));
        enabled.setMinHeight(inset * 3);
        form.addView(enabled);
        Set<String> selected = new LinkedHashSet<>();
        if (member != null && member.getAssignedServiceIds() != null) selected.addAll(member.getAssignedServiceIds());
        for (ServiceModel service : services) {
            if (!org.equals(service.getOrganizationId()) || service.getServiceId() == null) continue;
            String id = service.getServiceId();
            boolean active = Boolean.TRUE.equals(service.getIsActive());
            if (!active && !selected.contains(id)) continue;
            android.widget.CheckBox item = new android.widget.CheckBox(context);
            item.setText(item.getResources().getString(active ? R.string.workspace_service
                        : R.string.workspace_retired_service, service.getName(), id));
            item.setChecked(selected.contains(id));
            item.setMinHeight(inset * 3);
            item.setOnCheckedChangeListener((button, checked) -> {
                if (checked) selected.add(id); else selected.remove(id);
            });
            form.addView(item);
        }
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.addView(form);
        AlertDialog edit = new MaterialAlertDialogBuilder(context)
                .setTitle(member == null ? "Link existing staff" : "Staff assignments")
                .setView(scroll).setNegativeButton("Cancel", null).setPositiveButton("Review", null).show();
        dialog = edit;
        edit.getButton(-1).setOnClickListener(view -> {
            if (!valid.getAsBoolean()) return;
            String account = uid.getText().toString().trim();
            if (!account.matches("[A-Za-z0-9][A-Za-z0-9_~.-]{0,200}")) {
                uid.setError("Enter a valid staff ID");
                return;
            }
            boolean active = enabled.isChecked();
            List<String> ids = new ArrayList<>(selected);
            String message = account + "\n" + (active ? "Active" : "Suspended")
                    + "\nServices · " + (ids.isEmpty() ? "None" : android.text.TextUtils.join(", ", ids))
                    + "\nThis affects access at this center only. Accepted work is protected.";
            confirm(edit, "Save membership?", message, valid, reload, () -> member == null
                    ? commands.link(org, account, ids, active) : commands.assign(member, ids, active));
        });
    }

    void repair(CounterModel bay, BooleanSupplier valid, Runnable reload) {
        close();
        EditText field = new EditText(context);
        field.setMinHeight(context.getResources().getDimensionPixelSize(R.dimen.touch_target_min));
        field.setHint("Reason for correction");
        field.setMaxLines(4);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(240)});
        AlertDialog edit = new MaterialAlertDialogBuilder(context)
                .setTitle("Inspect " + bay.getCounterName())
                .setMessage("Unresolved token · " + bay.getCurrentTokenId()
                        + "\nThe server checks for a missing token and no active or reserved work before releasing this bay.")
                .setView(field).setNegativeButton("Cancel", null).setPositiveButton("Review", null).show();
        dialog = edit;
        edit.getButton(-1).setOnClickListener(view -> {
            if (!valid.getAsBoolean()) return;
            String reason = field.getText().toString().trim();
            if (reason.length() < 4) {
                field.setError("Provide a reason of at least four characters");
                return;
            }
            confirm(edit, "Clear stale bay reference?", bay.getCounterName() + "\n" + reason, valid,
                    reload, () -> commands.repair(bay, reason));
        });
    }

    private void confirm(AlertDialog edit, String title, String detail, BooleanSupplier valid,
                         Runnable reload, Supplier<Task<RepositoryResult<Void>>> operation) {
        edit.hide();
        AlertDialog review = new MaterialAlertDialogBuilder(context).setTitle(title)
                .setMessage(detail).setNegativeButton("Back", null).setPositiveButton("Confirm", null).show();
        dialog = review;
        review.setOnDismissListener(ignored -> {
            if (dialog == review && valid.getAsBoolean()) {
                dialog = edit;
                edit.show();
            } else edit.dismiss();
        });
        review.getButton(-1).setOnClickListener(view -> {
            if (!valid.getAsBoolean()) return;
            review.setCancelable(false);
            review.getButton(-1).setEnabled(false);
            review.getButton(-2).setEnabled(false);
            operation.get().addOnCompleteListener(task -> {
                if (!valid.getAsBoolean() || dialog != review) return;
                RepositoryResult<Void> result = task.isSuccessful() ? task.getResult() : null;
                if (result != null && result.isSuccess()) {
                    close();
                    Toast.makeText(context, "Change confirmed", Toast.LENGTH_SHORT).show();
                    reload.run();
                } else {
                    review.setMessage(detail + "\n\n" + (result == null ? "Unable to confirm. Check your connection."
                            : result.getMessage()) + "\nReview current assignments and reservations before retrying.");
                    review.setCancelable(true);
                    review.getButton(-2).setEnabled(true);
                }
            });
        });
    }
}
