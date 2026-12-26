package com.ubaid.queuepilot.fragments.admin;

import android.content.DialogInterface;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.databinding.DialogOrganizationEditorBinding;
import com.ubaid.queuepilot.databinding.DialogServiceEditorBinding;
import com.ubaid.queuepilot.models.OrganizationModel;
import com.ubaid.queuepilot.models.ServiceModel;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.CatalogManagementPolicy;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Supplier;

final class CatalogEditor {
    private final Fragment owner;
    private final CatalogManagementRepository repository=new CatalogManagementRepository();
    private AlertDialog dialog;
    CatalogEditor(Fragment owner){this.owner=owner;}
    void close(){if(dialog!=null){dialog.dismiss();dialog=null;}}
    private static String value(EditText e){return e.getText()==null?"":e.getText().toString().trim();}
    private static void error(TextView v,String message){v.setText(message);v.setVisibility(View.VISIBLE);}
    private void show(String title,View content,TextView errorView,Supplier<Task<RepositoryResult<Void>>> save,Runnable refresh){
        close();
        AlertDialog current=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(title).setView(content)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog=current;
        current.setOnDismissListener(d->{if(dialog==current)dialog=null;});
        current.show();
        current.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            errorView.setVisibility(View.GONE);
            Task<RepositoryResult<Void>> task=save.get(); if(task==null)return;
            current.setCancelable(false);current.setCanceledOnTouchOutside(false);
            current.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);
            current.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(false);
            current.getButton(DialogInterface.BUTTON_POSITIVE).setText(com.ubaid.queuepilot.R.string.qa_message_saving);
            task.addOnCompleteListener(done->{
                if(dialog!=current||!owner.isAdded()||owner.getView()==null)return;
                RepositoryResult<Void> r=done.isSuccessful()?done.getResult():null;
                if(r!=null&&r.isSuccess()){current.dismiss();refresh.run();return;}
                error(errorView,r==null?"Unable to confirm save. Close and refresh before retrying.":r.getMessage());
                current.getButton(DialogInterface.BUTTON_POSITIVE).setText(com.ubaid.queuepilot.R.string.qa_message_save);
                // Only invalid local input can be retried in the same dialog. Other failures require a fresh server read.
                current.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(r!=null&&r.getError()==RepositoryError.INVALID_INPUT);
                current.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(true);
                current.getButton(DialogInterface.BUTTON_NEGATIVE).setText(com.ubaid.queuepilot.R.string.qa_message_close);
                current.setCancelable(true);current.setCanceledOnTouchOutside(true);
            });
        });
    }
    void organization(String org,OrganizationModel model,Runnable refresh){
        DialogOrganizationEditorBinding b=DialogOrganizationEditorBinding.inflate(owner.getLayoutInflater());
        b.orgName.setText(model.getName());b.orgDescription.setText(model.getDescription());b.orgAddress.setText(model.getAddress());b.orgContact.setText(model.getContactNumber());
        show("Edit service center",b.getRoot(),b.formError,()->{
            String name=value(b.orgName),desc=value(b.orgDescription),address=value(b.orgAddress),contact=value(b.orgContact);
            if(!CatalogManagementPolicy.organization(name,desc,address,contact)){error(b.formError,"Enter a valid name, address and optional contact number.");return null;}
            return repository.updateOrganization(org,name,desc,address,contact);
        },refresh);
    }
    void service(String org,ServiceModel model,Runnable refresh){
        DialogServiceEditorBinding b=DialogServiceEditorBinding.inflate(owner.getLayoutInflater());
        CheckBox[] types={b.typeCar,b.typeMotorcycle,b.typeSuv,b.typeVan,b.typePickup,b.typeOther};
        if(model==null){b.serviceDuration.setText(com.ubaid.queuepilot.R.string.default_service_duration);b.serviceCapacity.setText(com.ubaid.queuepilot.R.string.default_service_capacity);b.servicePrice.setText(com.ubaid.queuepilot.R.string.default_service_price);b.typeCar.setChecked(true);b.allowAppointments.setChecked(true);b.allowWalkIns.setChecked(true);b.serviceActive.setChecked(true);}
        else{
            b.serviceName.setText(model.getName());b.serviceDescription.setText(model.getDescription());b.serviceCategory.setText(model.getCategory());
            b.servicePrice.setText(model.getPriceMinorUnits()==null?"":BigDecimal.valueOf(model.getPriceMinorUnits(),2).toPlainString());
            b.serviceDuration.setText(model.getEstimatedDurationMinutes()==null?"":String.valueOf(model.getEstimatedDurationMinutes()));
            b.serviceCapacity.setText(model.getMaximumDailyTokens()==null?"":String.valueOf(model.getMaximumDailyTokens()));
            for(int i=0;i<types.length;i++)types[i].setChecked(model.getSupportedVehicleTypes()!=null&&model.getSupportedVehicleTypes().contains(CatalogManagementPolicy.TYPES.get(i)));
            b.allowAppointments.setChecked(Boolean.TRUE.equals(model.getSupportsAppointments()));b.allowWalkIns.setChecked(Boolean.TRUE.equals(model.getSupportsWalkIns()));b.serviceActive.setChecked(Boolean.TRUE.equals(model.getIsActive()));
        }
        show(model==null?"Add service":"Edit service",b.getRoot(),b.formError,()->{
            List<String> selected=new ArrayList<>(); for(int i=0;i<types.length;i++)if(types[i].isChecked())selected.add(CatalogManagementPolicy.TYPES.get(i));
            String name=value(b.serviceName),desc=value(b.serviceDescription),category=value(b.serviceCategory);
            Long price=CatalogManagementPolicy.price(value(b.servicePrice)),duration=CatalogManagementPolicy.integer(value(b.serviceDuration),5,480),capacity=CatalogManagementPolicy.integer(value(b.serviceCapacity),1,1000);
            boolean ap=b.allowAppointments.isChecked(),walk=b.allowWalkIns.isChecked(),active=b.serviceActive.isChecked();
            if(ap&&duration!=null&&duration>60){error(b.formError,"Online appointments currently support services up to 60 minutes. Use walk-ins for longer jobs until scheduling is upgraded.");return null;}
            if(!CatalogManagementPolicy.service(name,desc,category,price,duration,capacity,selected,ap,walk,active)){error(b.formError,"Check name/category, price (0–1,000,000 PKR), duration, daily limit and vehicle types. Active services must accept at least one booking method.");return null;}
            return repository.saveService(org,model==null?null:model.getServiceId(),model==null?null:model.getUpdatedAt(),name,desc,category,price,duration,capacity,selected,ap,walk,active);
        },refresh);
    }
}
