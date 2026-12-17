package com.ubaid.queuepilot.fragments.customer;
import android.content.DialogInterface;
import android.view.View;
import android.widget.TextView;
import com.ubaid.queuepilot.R;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Consumer;

final class CustomerAppointmentDialogs {
    private final Fragment owner;private final String uid;
    private final CustomerAppointmentRepository mutations=new CustomerAppointmentRepository();
    private final VehicleRepository vehicles=new VehicleRepository();private final AppointmentSlotRepository slots=new AppointmentSlotRepository();private final ServiceRepository services=new ServiceRepository();
    private AlertDialog dialog;private boolean busy;
    CustomerAppointmentDialogs(Fragment owner,String uid){this.owner=owner;this.uid=uid;}
    private boolean valid(AlertDialog d){return d!=null&&d==dialog&&owner.isAdded()&&owner.getView()!=null&&Objects.equals(uid,FirebaseManager.getInstance().getCurrentUserId());}
    void close(){if(dialog!=null){AlertDialog old=dialog;dialog=null;old.dismiss();}busy=false;}
    private AlertDialog show(MaterialAlertDialogBuilder b){close();AlertDialog d=b.create();dialog=d;d.setOnDismissListener(x->{if(dialog==d){dialog=null;busy=false;}});d.show();return d;}
    private <T> void load(AlertDialog d,Task<RepositoryResult<T>> task,Consumer<T> action){task.addOnCompleteListener(done->{if(!valid(d))return;RepositoryResult<T> r=done.isSuccessful()?done.getResult():null;if(r==null||!r.isSuccess()||r.getData()==null){d.setMessage(r==null?"Unable to load. Close and retry.":r.getMessage());return;}action.accept(r.getData());});}
    private static String time(Timestamp t){if(t==null)return "Unavailable";SimpleDateFormat f=new SimpleDateFormat("EEE, dd MMM yyyy • hh:mm a",Locale.ENGLISH);f.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));return f.format(t.toDate())+" PKT";}
    private static boolean future(Timestamp t){return t!=null&&t.compareTo(Timestamp.now())>0;}
    void book(ServiceModel s,Runnable refresh){if(s.getServiceId()==null||s.getOrganizationId()==null||!Boolean.TRUE.equals(s.getSupportsAppointments()))return;
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Book appointment • "+s.getName()).setMessage("Checking compatible vehicles…").setNegativeButton("Close",null));
        load(d,vehicles.listMyActiveVehicles(),rows->{List<VehicleModel> eligible=new ArrayList<>();for(VehicleModel v:rows)if(v.getVehicleId()!=null&&uid.equals(v.getUserId())&&Boolean.TRUE.equals(v.getIsActive())&&s.getSupportedVehicleTypes()!=null&&s.getSupportedVehicleTypes().contains(v.getVehicleType()))eligible.add(v);if(eligible.isEmpty()){d.setMessage("No compatible active vehicle. Add one in My Garage.");return;}String[] labels=new String[eligible.size()];for(int i=0;i<labels.length;i++){VehicleModel v=eligible.get(i);labels[i]=v.getManufacturer()+" "+v.getModel()+" • "+v.getRegistrationNumber();}show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Choose vehicle").setItems(labels,(x,i)->{VehicleModel v=eligible.get(i);choose(s,v.getVehicleId(),labels[i],null,refresh);}).setNegativeButton("Cancel",null));});}
    private void choose(ServiceModel s,String vehicle,String label,AppointmentModel previous,Runnable refresh){
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Available appointments").setMessage("Checking available time slots…").setNegativeButton("Close",null));
        load(d,slots.listAvailableSlots(s.getOrganizationId(),s.getServiceId(),Timestamp.now()),rows->{List<AppointmentSlotModel> eligible=new ArrayList<>();for(AppointmentSlotModel item:rows)if(item.getSlotId()!=null&&"AVAILABLE".equals(item.getStatus())&&future(item.getStartTime())&&item.getEndTime()!=null&&item.getEndTime().compareTo(item.getStartTime())>0&&s.getOrganizationId().equals(item.getOrganizationId())&&s.getServiceId().equals(item.getServiceId()))eligible.add(item);if(eligible.isEmpty()){d.setMessage("No published future slots. Check again after the service center adds availability.");return;}eligible.sort(Comparator.comparing(AppointmentSlotModel::getStartTime));showSlots(s,vehicle,label,previous,refresh,eligible);});
    }
    private static String format(Timestamp t,String pattern){SimpleDateFormat f=new SimpleDateFormat(pattern,Locale.ENGLISH);f.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));return f.format(t.toDate());}
    private Chip choice(ChipGroup group,String label){
        Chip chip=(Chip)owner.getLayoutInflater().inflate(R.layout.item_nova_filter,group,false);
        chip.setId(View.generateViewId());chip.setText(label);chip.setCheckable(true);chip.setMinHeight(Math.round(48*owner.getResources().getDisplayMetrics().density));chip.setEnsureMinTouchTargetSize(true);group.addView(chip);return chip;
    }
    private void showSlots(ServiceModel s,String vehicle,String label,AppointmentModel previous,Runnable refresh,List<AppointmentSlotModel> eligible){
        View content=owner.getLayoutInflater().inflate(R.layout.dialog_customer_slot_picker,null,false);
        ((TextView)content.findViewById(R.id.customerSlotService)).setText(s.getName());
        ((TextView)content.findViewById(R.id.customerSlotVehicle)).setText(label);
        ChipGroup dates=content.findViewById(R.id.customerSlotDates),times=content.findViewById(R.id.customerSlotTimes);
        TextView summary=content.findViewById(R.id.customerSlotSummary);
        Map<String,List<AppointmentSlotModel>> byDay=new LinkedHashMap<>();
        for(AppointmentSlotModel slot:eligible)byDay.computeIfAbsent(format(slot.getStartTime(),"yyyy-MM-dd"),k->new ArrayList<>()).add(slot);
        AlertDialog picker=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(previous==null?"Book appointment":"Reschedule visit").setView(content).setNegativeButton("Cancel",null).setPositiveButton("Review booking",null));
        final AppointmentSlotModel[] selected={null};
        picker.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);
        Consumer<List<AppointmentSlotModel>> renderTimes=rows->{
            selected[0]=null;times.removeAllViews();summary.setText(com.ubaid.queuepilot.R.string.qa_message_choose_an_available_time);picker.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);
            for(AppointmentSlotModel slot:rows){
                Chip chip=choice(times,format(slot.getStartTime(),"h:mm a")+" – "+format(slot.getEndTime(),"h:mm a"));
                chip.setOnClickListener(v->{if(!valid(picker))return;selected[0]=slot;times.check(chip.getId());summary.setText(summary.getResources().getString(R.string.workspace_slot_range, time(slot.getStartTime()), time(slot.getEndTime())));picker.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(true);});
            }
        };
        boolean first=true;
        for(List<AppointmentSlotModel> rows:byDay.values()){
            Chip day=choice(dates,format(rows.get(0).getStartTime(),"EEE d MMM"));
            day.setOnClickListener(v->{if(!valid(picker))return;dates.check(day.getId());renderTimes.accept(rows);});
            if(first){dates.check(day.getId());renderTimes.accept(rows);first=false;}
        }
        picker.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{if(!valid(picker)||selected[0]==null)return;if(!future(selected[0].getStartTime())){summary.setText(com.ubaid.queuepilot.R.string.qa_message_this_time_has_passed_close_and_check_available_times_again);picker.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);return;}confirm(s,vehicle,label,selected[0],previous,refresh);});
    }
    private void confirm(ServiceModel s,String vehicle,String label,AppointmentSlotModel slot,AppointmentModel previous,Runnable refresh){boolean change=previous!=null;
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(change?"Confirm reschedule":"Confirm appointment").setMessage(s.getName()+"\n"+label+"\n"+time(slot.getStartTime())+"\nEnds: "+time(slot.getEndTime())+"\n"+(change?"Your old appointment remains unchanged if this operation fails.":"Availability is checked again when you confirm.")).setNegativeButton("Back",null).setPositiveButton(change?"Reschedule":"Book appointment",null));
        d.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(x->{if(valid(d)&&!busy)choose(s,vehicle,label,previous,refresh);});
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(x->{if(!valid(d)||busy)return;submit(d,change?mutations.reschedule(s.getOrganizationId(),s.getServiceId(),vehicle,slot,previous.getNotes()==null?"":previous.getNotes(),previous):mutations.book(s.getOrganizationId(),s.getServiceId(),vehicle,slot,""),refresh);});
    }
    void manage(AppointmentModel a,Runnable refresh){if(a.getAppointmentId()==null)return;
        if(!"CONFIRMED".equals(a.getStatus())||!future(a.getStartTime())){show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Appointment details").setMessage((a.getSnapshot()==null?"Vehicle service":a.getSnapshot().get("name"))+"\n"+a.getStatus()+"\n"+a.getVehicleLabel()+"\n"+time(a.getStartTime())+"\nEnds: "+time(a.getEndTime())).setNegativeButton("Close",null));return;}
        show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Visit · "+time(a.getStartTime())+"\nArrive up to 30 minutes early. Show Nova Pass to staff.").setItems(new String[]{"Reschedule appointment","Cancel appointment"},(d,i)->{if(i==0)reschedule(a,refresh);else cancel(a,refresh);}).setNegativeButton("Close",null));
    }
    private void reschedule(AppointmentModel a,Runnable refresh){if(a.getServiceId()==null||a.getVehicleId()==null)return;AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Reschedule").setMessage("Checking the service…").setNegativeButton("Close",null));load(d,services.getService(a.getServiceId()),s->{if(!Boolean.TRUE.equals(s.getIsActive())||!Boolean.TRUE.equals(s.getSupportsAppointments())||!Objects.equals(a.getOrganizationId(),s.getOrganizationId())){d.setMessage("This service is no longer available for appointments.");return;}choose(s,a.getVehicleId(),a.getVehicleLabel(),a,refresh);});}
    private void cancel(AppointmentModel a,Runnable refresh){AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Cancel appointment?").setMessage(time(a.getStartTime())+"\nYour appointment will be cancelled and its slot released. Its details will remain in your history.").setPositiveButton("Cancel appointment",null).setNegativeButton("Keep appointment",null));d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(x->{if(valid(d)&&!busy)submit(d,mutations.cancel(a),refresh);});}
    private <T> void submit(AlertDialog d,Task<RepositoryResult<T>> task,Runnable refresh){busy=true;d.setCancelable(false);d.setCanceledOnTouchOutside(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setText(com.ubaid.queuepilot.R.string.qa_message_processing);task.addOnCompleteListener(done->{if(!valid(d))return;busy=false;RepositoryResult<T> r=done.isSuccessful()?done.getResult():null;if(r!=null&&r.isSuccess()){close();android.widget.Toast.makeText(owner.requireContext(),"Appointment updated",android.widget.Toast.LENGTH_SHORT).show();refresh.run();return;}d.setMessage((r==null?"Operation not confirmed.":r.getMessage())+"\nClose and refresh bookings before trying again.");d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(true);d.getButton(DialogInterface.BUTTON_NEGATIVE).setText(com.ubaid.queuepilot.R.string.qa_message_close);d.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(v->{if(valid(d))close();});d.setCancelable(true);d.setCanceledOnTouchOutside(true);});}
}
