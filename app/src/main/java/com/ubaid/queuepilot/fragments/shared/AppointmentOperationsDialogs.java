package com.ubaid.queuepilot.fragments.shared;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Supplier;

/** Native lifecycle-bound staff/admin appointment actions. */
public final class AppointmentOperationsDialogs {
    private final Fragment owner;
    private final AppointmentOperationsRepository repo=new AppointmentOperationsRepository();
    private final QueueOperationsRepository queues=new QueueOperationsRepository();
    private android.app.Dialog current;
    public AppointmentOperationsDialogs(Fragment owner){this.owner=owner;}
    public void close(){if(current!=null){current.dismiss();current=null;}}
    private boolean active(){return owner.isAdded()&&owner.getView()!=null;}
    private void toast(String s){if(active())Toast.makeText(owner.requireContext(),s,Toast.LENGTH_LONG).show();}
    private void confirm(String title,String body,Supplier<Task<RepositoryResult<Void>>> operation,Runnable refresh){
        close();if(!active())return;
        AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(title).setMessage(body).setNegativeButton("Cancel",null).setPositiveButton("Confirm",null).create();current=d;d.show();
        d.getButton(-1).setOnClickListener(v->{d.setCancelable(false);d.setCanceledOnTouchOutside(false);d.getButton(-1).setEnabled(false);d.getButton(-2).setEnabled(false);d.getButton(-1).setText(com.ubaid.queuepilot.R.string.qa_message_working);operation.get().addOnCompleteListener(done->{if(current!=d||!active())return;RepositoryResult<Void> r=done.isSuccessful()?done.getResult():null;close();toast(r!=null&&r.isSuccess()?"Server confirmed":r==null?"Unable to confirm; refresh before retrying":r.getMessage());refresh.run();});});
    }
    public void visit(AppointmentModel a,Runnable refresh){
        close();if(!active())return;
        if("CHECKED_IN".equals(a.getStatus())){current=JobCompletionDialog.show(owner,String.valueOf(a.getVehicleLabel()),(notes,km)->repo.complete(a.getOrganizationId(),a.getServiceId(),a.getAppointmentId(),notes,km),refresh);return;}
        if(!"CONFIRMED".equals(a.getStatus()))return;
        String[] actions={"Check in customer","Mark no-show"};
        AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Manage appointment").setItems(actions,(x,i)->{
            if(i==0)confirm("Check in customer?","Available from 15 minutes before start until the end. This scheduled visit is handled separately from the walk-in queue.",()->repo.checkIn(a.getOrganizationId(),a.getServiceId(),a.getAppointmentId()),refresh);
            if(i==1)confirm("Mark no-show?","Only after the scheduled visit ends.",()->repo.noShow(a.getOrganizationId(),a.getServiceId(),a.getAppointmentId()),refresh);
        }).setNegativeButton("Close",null).create();current=d;d.show();
    }
    private String date(long millis){SimpleDateFormat f=new SimpleDateFormat("EEE, dd MMM yyyy • HH:mm 'PKT'",Locale.US);f.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));return f.format(new Date(millis));}
    public void bay(CounterModel b,Runnable refresh){
        close();if(!active())return;AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Appointment slots").setItems(new String[]{"Publish one-hour slot","View future slots"},(x,i)->{if(i==0)pick(b,refresh);else list(b,refresh);}).setNegativeButton("Close",null).create();current=d;d.show();
    }
    private void pick(CounterModel b,Runnable refresh){
        close();Calendar c=Calendar.getInstance(TimeZone.getTimeZone("Asia/Karachi"));
        DatePickerDialog d=new DatePickerDialog(owner.requireContext(),(v,y,m,day)->{
            if(!active())return;Calendar chosen=Calendar.getInstance(TimeZone.getTimeZone("Asia/Karachi"));chosen.clear();chosen.set(y,m,day,0,0,0);
            String[] hours=new String[24];for(int i=0;i<24;i++)hours[i]=String.format(Locale.US,"%02d:00 – %02d:00 PKT",i,(i+1)%24);
            AlertDialog h=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Choose starting hour").setItems(hours,(x,i)->{chosen.set(Calendar.HOUR_OF_DAY,i);long start=chosen.getTimeInMillis();confirm("Publish appointment slot?",date(start)+" for one hour. Only one slot per bay and hour is allowed.",()->repo.publish(b.getOrganizationId(),b.getServiceId(),b.getCounterId(),start),refresh);}).setNegativeButton("Cancel",null).create();current=h;h.show();
        },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH));current=d;d.show();
    }
    private void list(CounterModel b,Runnable refresh){
        close();AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Loading slots…").setNegativeButton("Cancel",null).create();current=d;d.show();
        repo.slots(b.getOrganizationId(),b.getServiceId(),b.getCounterId()).addOnCompleteListener(done->{if(current!=d||!active())return;RepositoryResult<List<AppointmentSlotModel>> r=done.isSuccessful()?done.getResult():null;close();if(r==null||!r.isSuccess()||r.getData()==null){toast(r==null?"Unable to load slots":r.getMessage());return;}List<AppointmentSlotModel> items=r.getData();if(items.isEmpty()){toast("No future slots");return;}String[] labels=new String[items.size()];for(int i=0;i<items.size();i++){AppointmentSlotModel s=items.get(i);labels[i]=(s.getStartTime()==null?"Unknown time":date(s.getStartTime().toDate().getTime()))+" • "+s.getStatus();}AlertDialog select=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Future slots").setItems(labels,(x,i)->{AppointmentSlotModel s=items.get(i);if(!Arrays.asList("AVAILABLE","BLOCKED").contains(s.getStatus())){toast("Reserved slots cannot be changed");return;}boolean block="AVAILABLE".equals(s.getStatus());confirm(block?"Block slot?":"Reopen slot?",labels[i],()->repo.block(b.getOrganizationId(),b.getServiceId(),s.getSlotId(),block),refresh);}).setNegativeButton("Close",null).create();current=select;select.show();});
    }
}
