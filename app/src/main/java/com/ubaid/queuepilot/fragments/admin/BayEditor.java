package com.ubaid.queuepilot.fragments.admin;

import android.content.DialogInterface;
import android.view.View;
import android.widget.ArrayAdapter;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.databinding.DialogBayEditorBinding;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import java.util.*;

final class BayEditor {
    private final Fragment owner;
    private final BayManagementRepository repo=new BayManagementRepository();
    private AlertDialog dialog;
    BayEditor(Fragment owner){this.owner=owner;}
    void close(){if(dialog!=null){dialog.dismiss();dialog=null;}}
    void show(String org,String sid,String serviceName,CounterModel bay,List<MembershipModel> members,Runnable refresh){
        close(); if(!owner.isAdded()||owner.getView()==null)return;
        DialogBayEditorBinding b=DialogBayEditorBinding.inflate(owner.getLayoutInflater());
        b.bayService.setText(serviceName);
        List<String> ids=new ArrayList<>(),labels=new ArrayList<>();ids.add(null);labels.add("Unassigned");
        for(MembershipModel m:members){if(org.equals(m.getOrganizationId())&&"STAFF".equals(m.getRole())&&Boolean.TRUE.equals(m.getIsActive())&&m.getUserId()!=null&&m.getAssignedServiceIds()!=null&&m.getAssignedServiceIds().contains(sid)&&!ids.contains(m.getUserId())){ids.add(m.getUserId());labels.add(m.getUserId());}}
        ArrayAdapter<String> adapter=new ArrayAdapter<>(owner.requireContext(),android.R.layout.simple_spinner_item,labels);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);b.bayStaff.setAdapter(adapter);
        if(bay!=null){b.bayName.setText(bay.getCounterName());b.bayActive.setChecked(Boolean.TRUE.equals(bay.getIsActive()));int at=ids.indexOf(bay.getAssignedStaffId());b.bayStaff.setSelection(Math.max(0,at));}
        else{b.bayActive.setChecked(true);b.bayActive.setEnabled(false);}
        AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(bay==null?"Create service bay":"Edit service bay").setView(b.getRoot()).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();dialog=d;
        d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            String name=b.bayName.getText()==null?"":b.bayName.getText().toString().trim();
            if(name.length()<2||name.length()>80){b.formError.setText(com.ubaid.queuepilot.R.string.qa_message_enter_a_name_of_2_80_characters);b.formError.setVisibility(View.VISIBLE);return;}
            int pos=b.bayStaff.getSelectedItemPosition();if(pos<0||pos>=ids.size())return;
            b.formError.setVisibility(View.GONE);d.setCancelable(false);d.setCanceledOnTouchOutside(false);d.getButton(-1).setEnabled(false);d.getButton(-2).setEnabled(false);
            repo.save(org,sid,bay==null?null:bay.getCounterId(),bay==null?null:bay.getUpdatedAt(),name,ids.get(pos),b.bayActive.isChecked()).addOnCompleteListener(done->{
                if(dialog!=d||!owner.isAdded()||owner.getView()==null)return;
                RepositoryResult<Void> result=done.isSuccessful()?done.getResult():null;
                if(result!=null&&result.isSuccess()){d.dismiss();refresh.run();return;}
                b.formError.setText(result==null?"Save could not be confirmed. Close and refresh.":result.getMessage());b.formError.setVisibility(View.VISIBLE);d.getButton(-2).setEnabled(true);d.getButton(-2).setText(com.ubaid.queuepilot.R.string.qa_message_close);d.setCancelable(true);d.setCanceledOnTouchOutside(true);
            });
        });
    }
}
