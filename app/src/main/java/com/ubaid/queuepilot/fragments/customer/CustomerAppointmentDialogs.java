package com.ubaid.queuepilot.fragments.customer;
import android.content.DialogInterface;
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
        load(d,slots.listAvailableSlots(s.getOrganizationId(),s.getServiceId(),Timestamp.now()),rows->{List<AppointmentSlotModel> eligible=new ArrayList<>();for(AppointmentSlotModel item:rows)if(item.getSlotId()!=null&&"AVAILABLE".equals(item.getStatus())&&future(item.getStartTime())&&item.getEndTime()!=null&&item.getEndTime().compareTo(item.getStartTime())>0&&s.getOrganizationId().equals(item.getOrganizationId())&&s.getServiceId().equals(item.getServiceId()))eligible.add(item);if(eligible.isEmpty()){d.setMessage("No published future slots. Check again after the service center adds availability.");return;}String[] labels=new String[eligible.size()];for(int i=0;i<labels.length;i++)labels[i]=time(eligible.get(i).getStartTime())+"\nEnds: "+time(eligible.get(i).getEndTime());show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Choose time • up to 50 slots").setItems(labels,(x,i)->confirm(s,vehicle,label,eligible.get(i),previous,refresh)).setNegativeButton("Cancel",null));});
    }
    private void confirm(ServiceModel s,String vehicle,String label,AppointmentSlotModel slot,AppointmentModel previous,Runnable refresh){boolean change=previous!=null;
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(change?"Confirm reschedule":"Confirm appointment").setMessage(s.getName()+"\n"+label+"\n"+time(slot.getStartTime())+"\nEnds: "+time(slot.getEndTime())+"\n"+(change?"Your old appointment remains unchanged if this operation fails.":"Availability is checked again when you confirm.")).setNegativeButton("Back",null).setPositiveButton(change?"Reschedule":"Book appointment",null));
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(x->{if(!valid(d)||busy)return;submit(d,change?mutations.reschedule(s.getOrganizationId(),s.getServiceId(),vehicle,slot.getSlotId(),previous.getNotes()==null?"":previous.getNotes(),previous.getAppointmentId()):mutations.book(s.getOrganizationId(),s.getServiceId(),vehicle,slot.getSlotId(),""),refresh);});
    }
    void manage(AppointmentModel a,Runnable refresh){if(a.getAppointmentId()==null)return;
        if(!"CONFIRMED".equals(a.getStatus())||!future(a.getStartTime())){show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Appointment details").setMessage(a.getStatus()+"\n"+a.getVehicleLabel()+"\n"+time(a.getStartTime())+"\nEnds: "+time(a.getEndTime())).setNegativeButton("Close",null));return;}
        show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Manage appointment").setItems(new String[]{"Reschedule appointment","Cancel appointment"},(d,i)->{if(i==0)reschedule(a,refresh);else cancel(a,refresh);}).setNegativeButton("Close",null));
    }
    private void reschedule(AppointmentModel a,Runnable refresh){if(a.getServiceId()==null||a.getVehicleId()==null)return;AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Reschedule").setMessage("Checking the service…").setNegativeButton("Close",null));load(d,services.getService(a.getServiceId()),s->{if(!Boolean.TRUE.equals(s.getIsActive())||!Boolean.TRUE.equals(s.getSupportsAppointments())||!Objects.equals(a.getOrganizationId(),s.getOrganizationId())){d.setMessage("This service is no longer available for appointments.");return;}choose(s,a.getVehicleId(),a.getVehicleLabel(),a,refresh);});}
    private void cancel(AppointmentModel a,Runnable refresh){AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Cancel appointment?").setMessage(time(a.getStartTime())+"\nYour appointment will be cancelled and its slot released. It will no longer appear in your bookings.").setPositiveButton("Cancel appointment",null).setNegativeButton("Keep appointment",null));d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(x->{if(valid(d)&&!busy)submit(d,mutations.cancel(a.getAppointmentId()),refresh);});}
    private <T> void submit(AlertDialog d,Task<RepositoryResult<T>> task,Runnable refresh){busy=true;d.setCancelable(false);d.setCanceledOnTouchOutside(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setText("Processing…");task.addOnCompleteListener(done->{if(!valid(d))return;busy=false;RepositoryResult<T> r=done.isSuccessful()?done.getResult():null;if(r!=null&&r.isSuccess()){close();refresh.run();return;}d.setMessage((r==null?"Operation not confirmed.":r.getMessage())+"\nClose and refresh bookings before trying again.");d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(true);d.getButton(DialogInterface.BUTTON_NEGATIVE).setText("Close");d.setCancelable(true);d.setCanceledOnTouchOutside(true);});}
}
