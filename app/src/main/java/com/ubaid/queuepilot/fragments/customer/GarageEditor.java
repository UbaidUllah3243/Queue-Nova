package com.ubaid.queuepilot.fragments.customer;

import android.content.DialogInterface;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.databinding.DialogGarageEditorBinding;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.models.VehicleModel;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.GaragePolicy;
import java.util.Calendar;
import java.util.List;
import java.util.Objects;

final class GarageEditor {
    private final Fragment owner;
    private final VehicleRepository repo;
    private final String uid;
    private AlertDialog dialog;
    GarageEditor(Fragment owner,VehicleRepository repo,String uid){this.owner=owner;this.repo=repo;this.uid=uid;}
    void close(){if(dialog!=null){AlertDialog old=dialog;dialog=null;old.dismiss();}}
    private boolean valid(AlertDialog d){return dialog==d&&owner.isAdded()&&owner.getView()!=null&&uid!=null&&Objects.equals(uid,FirebaseManager.getInstance().getCurrentUserId());}
    private String value(EditText e){return GaragePolicy.clean(e.getText()==null?null:e.getText().toString());}
    private void options(Spinner spinner,List<String> items,String selected){
        ArrayAdapter<String> adapter=new ArrayAdapter<>(owner.requireContext(),android.R.layout.simple_spinner_item,items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);spinner.setAdapter(adapter);
        int index=items.indexOf(selected); if(index>=0)spinner.setSelection(index);
    }
    private AlertDialog show(MaterialAlertDialogBuilder builder){
        close(); AlertDialog d=builder.create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();return d;
    }
    private void submit(AlertDialog d,Task<RepositoryResult<Void>> task,Runnable refresh,java.util.function.Consumer<String> error){
        d.setCancelable(false);d.setCanceledOnTouchOutside(false);
        d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(false);
        d.getButton(DialogInterface.BUTTON_POSITIVE).setText(com.ubaid.queuepilot.R.string.qa_message_saving);
        task.addOnCompleteListener(done->{
            if(!valid(d))return;
            RepositoryResult<Void> result=done.isSuccessful()?done.getResult():null;
            if(result!=null&&result.isSuccess()){d.dismiss();refresh.run();return;}
            error.accept(result==null?"Save not confirmed. Close and refresh before retrying.":result.getMessage());
            d.getButton(DialogInterface.BUTTON_POSITIVE).setText(com.ubaid.queuepilot.R.string.qa_message_save);
            d.getButton(DialogInterface.BUTTON_NEGATIVE).setText(com.ubaid.queuepilot.R.string.qa_message_close);d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(true);
            d.setCancelable(true);d.setCanceledOnTouchOutside(true);
        });
    }
    void edit(VehicleModel old,Runnable refresh){
        DialogGarageEditorBinding b=DialogGarageEditorBinding.inflate(owner.getLayoutInflater());
        String id=old==null?repo.newVehicleId():old.getVehicleId();
        if(old!=null){b.make.setText(old.getManufacturer());b.model.setText(old.getModel());b.registration.setText(old.getRegistrationNumber());b.year.setText(old.getManufacturingYear()==null?"":String.valueOf(old.getManufacturingYear()));b.vehicleColor.setText(old.getColor());}
        options(b.vehicleType,GaragePolicy.TYPES,old==null?null:old.getVehicleType());
        options(b.fuelType,GaragePolicy.FUELS,old==null?null:old.getFuelType());
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(old==null?"Register vehicle":"Edit vehicle").setView(b.getRoot()).setNegativeButton("Cancel",null).setPositiveButton("Save",null));
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!valid(d))return;
            String make=value(b.make),model=value(b.model),reg=GaragePolicy.registration(value(b.registration)),color=value(b.vehicleColor),type=String.valueOf(b.vehicleType.getSelectedItem()),fuel=String.valueOf(b.fuelType.getSelectedItem());
            int now=Calendar.getInstance().get(Calendar.YEAR);Long year=GaragePolicy.year(value(b.year),now);
            if(!GaragePolicy.valid(make,model,year,reg,type,fuel,color,now)){b.formError.setText(com.ubaid.queuepilot.R.string.qa_message_check_make_model_year_registration_vehicle_type_and_fuel_typ);b.formError.setVisibility(View.VISIBLE);return;}
            VehicleModel vehicle=new VehicleModel();vehicle.setVehicleId(id);vehicle.setUserId(uid);vehicle.setManufacturer(make);vehicle.setModel(model);vehicle.setRegistrationNumber(reg);vehicle.setManufacturingYear(year);vehicle.setVehicleType(type);vehicle.setFuelType(fuel);vehicle.setColor(color);vehicle.setIsActive(true);
            if(old!=null)vehicle.setUpdatedAt(old.getUpdatedAt());
            b.formError.setVisibility(View.GONE);
            submit(d,old==null?repo.createVehicle(vehicle):repo.updateVehicle(vehicle),refresh,msg->{b.formError.setText(msg);b.formError.setVisibility(View.VISIBLE);});
        });
    }
    void lifecycle(VehicleModel v,Runnable refresh){
        boolean activate=!Boolean.TRUE.equals(v.getIsActive());
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(activate?"Reactivate vehicle?":"Archive vehicle?")
            .setMessage(activate?"Make this vehicle available for future bookings.":"Hide this vehicle from future booking selection. Existing bookings and service history are not cancelled or deleted.")
            .setNegativeButton("Cancel",null).setPositiveButton(activate?"Reactivate":"Archive",null));
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(x->{if(valid(d))submit(d,repo.setActive(v.getVehicleId(),v.getUpdatedAt(),activate),refresh,d::setMessage);});
    }
}
