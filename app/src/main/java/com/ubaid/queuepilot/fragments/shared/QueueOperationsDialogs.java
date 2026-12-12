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
        EditText input=notes?new EditText(owner.requireContext()):null;if(input!=null){input.setHint("Service notes (optional)");input.setMaxLines(4);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});b.setView(input);}
        AlertDialog d=b.create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            d.setCancelable(false);d.setCanceledOnTouchOutside(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setText("Working…");
            operation.apply(input==null?"":input.getText().toString().trim()).addOnCompleteListener(done->{
                if(dialog!=d||!owner.isAdded()||owner.getView()==null)return;
                RepositoryResult<Void> r=done.isSuccessful()?done.getResult():null;
                d.dismiss();Toast.makeText(owner.requireContext(),r!=null&&r.isSuccess()?"Server confirmed":r==null?"Unable to confirm. Refresh before retrying.":r.getMessage(),Toast.LENGTH_LONG).show();refresh.run();
            });
        });
    }
    public void openToday(String org,String service,Runnable refresh){confirm("Open today's queue?","A single queue is created for this service and Pakistan service date. Existing queues are not reset.",false,n->repo.openToday(org,service),refresh);}
    public void state(String org,String service,String queue,String status,Runnable refresh){confirm("Set queue to "+status+"?","Pausing stops new tokens. Closing requires no waiting or processing tokens.",false,n->repo.state(org,service,queue,status),refresh);}
    public void next(String org,String service,String queue,Runnable refresh){
        close();AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Find next customer").setMessage("Checking the server…").setNegativeButton("Cancel",null).create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
        repo.nextWaiting(org,service,queue).addOnCompleteListener(done->{
            if(dialog!=d||!owner.isAdded()||owner.getView()==null)return;
            RepositoryResult<List<TokenModel>> r=done.isSuccessful()?done.getResult():null;d.dismiss();
            if(r==null||!r.isSuccess()||r.getData()==null){Toast.makeText(owner.requireContext(),r==null?"Unable to load waiting tokens":r.getMessage(),Toast.LENGTH_LONG).show();return;}
            if(r.getData().isEmpty()){Toast.makeText(owner.requireContext(),"No waiting tokens",Toast.LENGTH_SHORT).show();refresh.run();return;}
            TokenModel t=r.getData().get(0);confirm("Call "+t.getTokenNumber()+"?",String.valueOf(t.getVehicleLabel())+"\nThe queue must have a free processing lane.",false,n->repo.move(org,service,queue,t.getTokenId(),"CALLED",n),refresh);
        });
    }
    public void token(String org,String service,String queue,TokenModel t,Runnable refresh){
        String[] labels,states;switch(t.getStatus()){
            case "WAITING":labels=new String[]{"Cancel waiting token"};states=new String[]{"CANCELLED"};break;
            case "CALLED":labels=new String[]{"Start service","Mark no-show"};states=new String[]{"SERVING","NO_SHOW"};break;
            case "SERVING":labels=new String[]{"Complete service"};states=new String[]{"COMPLETED"};break;
            default:return;
        }
        close();AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(t.getTokenNumber()).setItems(labels,(x,i)->confirm(labels[i]+"?",String.valueOf(t.getVehicleLabel()),"COMPLETED".equals(states[i]),n->repo.move(org,service,queue,t.getTokenId(),states[i],n),refresh)).setNegativeButton("Close",null).create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});d.show();
    }
}
