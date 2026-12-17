package com.ubaid.queuepilot.fragments.customer;
import android.content.DialogInterface;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import java.util.*;
import java.util.function.Consumer;
final class QueueCustomerDialogs {
    private final Fragment owner; private final String uid;
    private final CustomerQueueRepository mutations=new CustomerQueueRepository();
    private final QueueRepository queues=new QueueRepository(); private final VehicleRepository vehicles=new VehicleRepository();
    private final ServiceRepository services=new ServiceRepository();
    private AlertDialog dialog; private ListenerRegistration tokenListener,queueListener;
    private DocumentSnapshot liveToken,liveQueue; private Long duration; private boolean busy;
    QueueCustomerDialogs(Fragment owner,String uid){this.owner=owner;this.uid=uid;}
    private boolean valid(AlertDialog d){return d!=null&&d==dialog&&owner.isAdded()&&owner.getView()!=null&&Objects.equals(uid,FirebaseManager.getInstance().getCurrentUserId());}
    private void detach(){if(tokenListener!=null)tokenListener.remove();if(queueListener!=null)queueListener.remove();tokenListener=null;queueListener=null;liveToken=null;liveQueue=null;duration=null;busy=false;}
    void close(){detach();if(dialog!=null){AlertDialog old=dialog;dialog=null;old.dismiss();}}
    private AlertDialog show(MaterialAlertDialogBuilder builder){close();AlertDialog d=builder.create();dialog=d;d.setOnDismissListener(x->{if(dialog==d){dialog=null;detach();}});d.show();return d;}
    private <T> void load(AlertDialog d,Task<RepositoryResult<T>> task,Consumer<T> success){task.addOnCompleteListener(result->{if(!valid(d))return;RepositoryResult<T> r=result.isSuccessful()?result.getResult():null;if(r==null||!r.isSuccess()||r.getData()==null){d.setMessage(r==null?"Unable to load. Close and retry.":r.getMessage());return;}success.accept(r.getData());});}
    void join(ServiceModel service,Runnable refresh){
        if(service.getServiceId()==null||service.getOrganizationId()==null||!Boolean.TRUE.equals(service.getSupportsWalkIns()))return;
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Join queue • "+service.getName()).setMessage("Checking today's open queue…").setNegativeButton("Close",null));
        load(d,queues.listServiceQueues(service.getOrganizationId(),service.getServiceId(),QueueCustomerPolicy.today(System.currentTimeMillis())),list->{
            List<QueueModel> open=new ArrayList<>(); for(QueueModel q:list)if("OPEN".equals(q.getStatus())&&q.getQueueId()!=null&&service.getServiceId().equals(q.getServiceId())&&service.getOrganizationId().equals(q.getOrganizationId()))open.add(q);
            if(open.size()!=1){d.setMessage(open.isEmpty()?"No queue is open today. Check again when staff opens the queue.":"Multiple queues found. Ask the service center to resolve its configuration.");return;}
            QueueModel q=open.get(0);d.setMessage("Checking compatible registered vehicles…");
            load(d,vehicles.listMyActiveVehicles(),rows->{
                List<VehicleModel> eligible=new ArrayList<>();for(VehicleModel v:rows)if(v.getVehicleId()!=null&&uid.equals(v.getUserId())&&Boolean.TRUE.equals(v.getIsActive())&&service.getSupportedVehicleTypes()!=null&&service.getSupportedVehicleTypes().contains(v.getVehicleType()))eligible.add(v);
                if(eligible.isEmpty()){d.setMessage("No compatible active vehicle found. Register or reactivate one in My Garage.");return;}
                String[] labels=new String[eligible.size()];for(int i=0;i<labels.length;i++){VehicleModel v=eligible.get(i);labels[i]=v.getManufacturer()+" "+v.getModel()+" • "+v.getRegistrationNumber();}
                show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Select vehicle").setItems(labels,(x,i)->confirm(service,q,eligible.get(i),refresh)).setNegativeButton("Cancel",null));
            });
        });
    }
    private void confirm(ServiceModel service,QueueModel q,VehicleModel v,Runnable refresh){
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Confirm digital token").setMessage(service.getName()+"\n"+v.getRegistrationNumber()+"\nToday • "+q.getServiceDate()+"\nExisting active token will be reused. Capacity and eligibility will be checked again on the server.").setNegativeButton("Cancel",null).setPositiveButton("Join queue",null));
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(x->{if(valid(d))submit(d,mutations.join(q.getQueueId(),v.getVehicleId()),id->{close();refresh.run();});});
    }
    private <T> void submit(AlertDialog d,Task<RepositoryResult<T>> task,Consumer<T> success){
        if(busy)return;busy=true;d.setCancelable(false);d.setCanceledOnTouchOutside(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_POSITIVE).setText(com.ubaid.queuepilot.R.string.qa_message_processing);
        task.addOnCompleteListener(done->{if(!valid(d))return;busy=false;RepositoryResult<T> r=done.isSuccessful()?done.getResult():null;if(r!=null&&r.isSuccess()){success.accept(r.getData());return;}d.setMessage((r==null?"Operation not confirmed.":r.getMessage())+"\nClose and refresh bookings before trying again.");d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);d.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(true);d.getButton(DialogInterface.BUTTON_NEGATIVE).setText(com.ubaid.queuepilot.R.string.qa_message_close);d.setCancelable(true);d.setCanceledOnTouchOutside(true);});
    }
    void track(TokenModel item,Runnable refresh){
        if(item.getTokenId()==null||item.getQueueId()==null)return;
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Live token • "+item.getTokenNumber()).setMessage("Waiting for server confirmation…").setNegativeButton("Close",null).setPositiveButton("Cancel token",null));
        d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(x->{if(!valid(d)||busy||!confirmed(liveToken)||!"WAITING".equals(liveToken.toObject(TokenModel.class).getStatus())||!"ONLINE".equals(liveToken.getString("source")))return;confirmCancel(liveToken.toObject(TokenModel.class),refresh);});
        FirebaseFirestore db=FirebaseManager.getInstance().getFirestore();
        tokenListener=db.collection("tokens").document(item.getTokenId()).addSnapshotListener(MetadataChanges.INCLUDE,(snap,error)->{if(!valid(d)||busy)return;liveToken=error==null?snap:null;render(d);});
        queueListener=db.collection("queueSummaries").document(item.getQueueId()).addSnapshotListener(MetadataChanges.INCLUDE,(snap,error)->{if(!valid(d)||busy)return;liveQueue=error==null?snap:null;render(d);});
        if(item.getServiceId()!=null)services.getService(item.getServiceId()).addOnCompleteListener(done->{if(!valid(d)||busy)return;if(done.isSuccessful()&&done.getResult()!=null&&done.getResult().isSuccess()&&done.getResult().getData()!=null)duration=done.getResult().getData().getEstimatedDurationMinutes();render(d);});
    }
    private static boolean confirmed(DocumentSnapshot s){return s!=null&&s.exists()&&!s.getMetadata().isFromCache()&&!s.getMetadata().hasPendingWrites();}
    private int rankRequest;
    private void render(AlertDialog d){
        final int stamp = ++rankRequest;
        if(!valid(d)||busy)return;boolean ok=confirmed(liveToken)&&uid.equals(liveToken.getString("userId"));
        d.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(ok&&"WAITING".equals(liveToken.toObject(TokenModel.class).getStatus())&&"ONLINE".equals(liveToken.getString("source")));
        if(!ok){d.setMessage("Live token unavailable. Reconnect to confirm the current status.");return;}
        String status=liveToken.toObject(TokenModel.class).getStatus();String msg="Status: "+status+"\nVehicle: "+liveToken.getString("vehicleLabel");String bay=liveToken.getString("counterId");if(bay!=null)msg+="\nAssigned bay reference: "+bay;
        if(confirmed(liveQueue)&&Objects.equals(liveToken.getString("queueId"),liveQueue.getId())){
            Long count=liveQueue.getLong("waitingCount");msg+="\nQueue: "+liveQueue.getString("status")+"\nTotal waiting: "+(count==null?"Unavailable":count);
            if ("WAITING".equals(status)) {
                String details = msg + "\nPosition at last check • no guaranteed ETA";
                d.setMessage(details + "\nChecking position…");
                new CommandRepository().submit("position", "record", liveToken.getId()).addOnCompleteListener(done -> {
                    if (valid(d) && stamp == rankRequest && !busy) {
                        d.setMessage(details + "\n" + (done.isSuccessful() && done.getResult().isSuccess()
                                ? done.getResult().getData() + " ahead of you" : "Position unavailable"));
                    }
                });
                return;
            }
        }else msg+="\nQueue summary not server-confirmed.";
        d.setMessage(msg);
    }
    private void confirmCancel(TokenModel item,Runnable refresh){
        AlertDialog d=show(new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Cancel "+item.getTokenNumber()+"?").setMessage("Release your active token and leave the queue. This is only allowed while waiting.").setNegativeButton("Keep token",null).setPositiveButton("Cancel token",null));
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(x->{if(valid(d))submit(d,mutations.cancel(item),ignored->{close();refresh.run();});});
    }
}
