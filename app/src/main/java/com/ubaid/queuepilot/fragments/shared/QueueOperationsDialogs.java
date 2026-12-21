package com.ubaid.queuepilot.fragments.shared;

import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.models.TokenModel;
import com.ubaid.queuepilot.models.CounterModel;
import com.ubaid.queuepilot.repositories.*;
import java.util.*;
import java.util.function.*;

/** Confirmed native dialogs. Call next uses the oldest server-visible waiting token. */
public final class QueueOperationsDialogs {
    private final Fragment owner;
    private final QueueOperationsRepository repo=new QueueOperationsRepository();
    private AlertDialog dialog;
    private DatePickerDialog dateDialog;
    public QueueOperationsDialogs(Fragment owner){this.owner=owner;}
    public void close(){if(dialog!=null){dialog.dismiss();dialog=null;}if(dateDialog!=null){dateDialog.dismiss();dateDialog=null;}}
    public void pickDate(Consumer<String> chosen){
        close();Calendar c=Calendar.getInstance(TimeZone.getTimeZone("Asia/Karachi"));
        dateDialog=new DatePickerDialog(owner.requireContext(),(v,y,m,d)->chosen.accept(String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d)),c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH));dateDialog.show();
    }
    private void confirm(String title,String message,boolean notes,Function<String,Task<RepositoryResult<Void>>> operation,Runnable refresh){
        close();MaterialAlertDialogBuilder b=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(title).setMessage(message).setNegativeButton("Cancel",null).setPositiveButton("Confirm",null);
        EditText input = notes ? new EditText(owner.requireContext()) : null;
        if (input != null) {
            input.setMinHeight(input.getResources().getDimensionPixelSize(com.ubaid.queuepilot.R.dimen.touch_target_min));
            input.setHint("Service notes (optional)");
            input.setMaxLines(4);
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
            b.setView(input);
        }
        AlertDialog d=b.create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            d.setCancelable(false);d.setCanceledOnTouchOutside(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setText(com.ubaid.queuepilot.R.string.qa_message_working);
            operation.apply(input==null?"":input.getText().toString().trim()).addOnCompleteListener(done->{
                if(dialog!=d||!owner.isAdded()||owner.getView()==null)return;
                RepositoryResult<Void> r=done.isSuccessful()?done.getResult():null;
                d.dismiss();Toast.makeText(owner.requireContext(),r!=null&&r.isSuccess()?"Server confirmed":r==null?"Unable to confirm. Refresh before retrying.":r.getMessage(),Toast.LENGTH_LONG).show();refresh.run();
            });
        });
    }
    public void openToday(String org,String service,Runnable refresh){confirm("Open today's queue?","A single queue is created for this service and Pakistan service date. Existing queues are not reset.",false,n->repo.openToday(org,service),refresh);}
    public void state(String org,String service,String queue,Long revision,String status,Runnable refresh){confirm("Set queue to "+status+"?","Pausing stops new tokens. Closing requires no waiting or processing tokens.",false,n->repo.state(org,service,queue,revision,status),refresh);}
    public void next(String org,String service,String queue,Runnable refresh){
        close();AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Find next customer").setMessage("Checking the server…").setNegativeButton("Cancel",null).create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
        repo.nextWaiting(org,service,queue).addOnCompleteListener(done->{
            if(dialog!=d||!owner.isAdded()||owner.getView()==null)return;
            RepositoryResult<List<TokenModel>> r=done.isSuccessful()?done.getResult():null;d.dismiss();
            if(r==null||!r.isSuccess()||r.getData()==null){Toast.makeText(owner.requireContext(),r==null?"Unable to load waiting tokens":r.getMessage(),Toast.LENGTH_LONG).show();return;}
            if(r.getData().isEmpty()){Toast.makeText(owner.requireContext(),"No waiting tokens",Toast.LENGTH_SHORT).show();refresh.run();return;}
            TokenModel t=r.getData().get(0);chooseBay(org,service,queue,t,refresh);
        });
    }
    private void chooseBay(String org,String service,String queue,TokenModel t,Runnable refresh){
        close();AlertDialog loading=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Find available service bays").setMessage("Checking the server…").setNegativeButton("Cancel",null).create();dialog=loading;loading.setOnDismissListener(x->{if(dialog==loading)dialog=null;});loading.show();
        new CounterRepository().listServiceCounters(org,service).addOnCompleteListener(done->{
            if(dialog!=loading||!owner.isAdded()||owner.getView()==null)return;
            RepositoryResult<List<CounterModel>> r=done.isSuccessful()?done.getResult():null;loading.dismiss();
            if(r==null||!r.isSuccess()||r.getData()==null){Toast.makeText(owner.requireContext(),"Unable to load bays. Refresh before retrying.",Toast.LENGTH_LONG).show();return;}
            String uid=com.ubaid.queuepilot.firebase.FirebaseManager.getInstance().getCurrentUserId();
            List<CounterModel> available=new ArrayList<>();for(CounterModel b:r.getData())if(Boolean.TRUE.equals(b.getIsActive())&&"AVAILABLE".equals(b.getStatus())&&b.getCurrentTokenId()==null)available.add(b);
            available.sort(Comparator.comparingInt((CounterModel b)->Objects.equals(uid,b.getAssignedStaffId())?0:b.getAssignedStaffId()==null?1:2).thenComparing(b->String.valueOf(b.getCounterName())));
            List<String> names=new ArrayList<>();for(CounterModel b:available)names.add(String.valueOf(b.getCounterName())+(Objects.equals(uid,b.getAssignedStaffId())?" • Your bay":b.getAssignedStaffId()==null?" • Unassigned":" • Assigned"));
            if(names.isEmpty()){Toast.makeText(owner.requireContext(),"No available service bay",Toast.LENGTH_LONG).show();return;}
            AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Call "+t.getTokenNumber()+" • Select bay").setItems(names.toArray(new String[0]),(x,i)->{
                String bid=i<available.size()?available.get(i).getCounterId():null;
                confirm("Call "+t.getTokenNumber()+"?",String.valueOf(t.getVehicleLabel())+"\n"+names.get(i)+"\nAvailability and permissions are validated on the server.",false,n->repo.move(org,service,queue,t,"CALLED",n,bid),refresh);
            }).setNegativeButton("Cancel",null).create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
        });
    }
    public void token(String org,String service,String queue,TokenModel t,Runnable refresh){
        String[] labels,states;switch(t.getStatus()){
            case "EXPIRED":labels=new String[]{"Release expired token"};states=new String[]{"EXPIRED"};break;
            case "WAITING":labels=new String[]{"Cancel waiting token"};states=new String[]{"CANCELLED"};break;
            case "CALLED":if(t.getArrivedAt()==null){
                labels=new String[]{"Mark no-show"};states=new String[]{"NO_SHOW"};
            }else{
                labels=new String[]{"Start service"};states=new String[]{"SERVING"};
            }break;
            case "SERVING":labels=new String[]{"Complete service"};states=new String[]{"COMPLETED"};break;
            default:return;
        }
        close();AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(t.getTokenNumber()+(t.getCounterId()==null?"":" • Assigned bay")).setItems(labels,(x,i)->confirm(labels[i]+"?",String.valueOf(t.getVehicleLabel()),"COMPLETED".equals(states[i]),n->repo.move(org,service,queue,t,states[i],n),refresh)).setNegativeButton("Close",null).create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
    }
}
