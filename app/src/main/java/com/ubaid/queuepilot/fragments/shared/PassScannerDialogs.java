package com.ubaid.queuepilot.fragments.shared;
import android.widget.EditText;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.PassPolicy;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
/** Scanning does not authorize a mutation. All record lookups use SERVER and existing rules. */
public final class PassScannerDialogs {
    private static final Map<Fragment,Long> cameraReturns=new WeakHashMap<>();
    public static boolean consumeCameraReturn(Fragment fragment){Long start=cameraReturns.remove(fragment);return start!=null&&android.os.SystemClock.elapsedRealtime()-start<600000L;}
    private final Fragment owner;private final TokenRepository tokens=new TokenRepository();private final AppointmentRepository visits=new AppointmentRepository();
    private ActivityResultLauncher<ScanOptions> launcher;private AlertDialog dialog;private int generation;
    public PassScannerDialogs(Fragment owner){this.owner=owner;}
    public void close(){cameraReturns.remove(owner);generation++;if(dialog!=null){dialog.dismiss();dialog=null;}if(launcher!=null){launcher.unregister();launcher=null;}}
    private boolean active(BooleanSupplier valid,int g){return generation==g&&owner.isAdded()&&owner.getView()!=null&&valid.getAsBoolean();}
    private void toast(String s){if(owner.isAdded())Toast.makeText(owner.requireContext(),s,Toast.LENGTH_LONG).show();}
    public void open(String type,String org,String sid,String queue,BooleanSupplier valid,Consumer<TokenModel> tokenAction,Consumer<AppointmentModel> visitAction){
        close();if(!valid.getAsBoolean())return;int g=generation;
        AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Verify QueueNova pass").setItems(new String[]{"Scan QR using camera","Enter pass code manually"},(x,i)->{
            if(!active(valid,g))return;
            Consumer<String> verify=value->verify(value,type,org,sid,queue,valid,g,tokenAction,visitAction);
            if(i==1){manual(verify);return;}
            try{launcher=owner.requireActivity().getActivityResultRegistry().register("qn-scan-"+UUID.randomUUID(),new ScanContract(),result->{if(launcher!=null){launcher.unregister();launcher=null;}if(active(valid,g)&&result.getContents()!=null)verify.accept(result.getContents());});
                ScanOptions options=new ScanOptions();options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);options.setPrompt("Scan QueueNova QR pass");options.setBeepEnabled(false);options.setBarcodeImageEnabled(false);cameraReturns.put(owner,android.os.SystemClock.elapsedRealtime());launcher.launch(options);
            }catch(RuntimeException e){cameraReturns.remove(owner);if(launcher!=null){launcher.unregister();launcher=null;}toast("Camera unavailable. Enter the pass code manually.");manual(verify);}
        }).setNegativeButton("Cancel",null).create();dialog=d;d.show();
    }
    private void manual(Consumer<String> verify){EditText e=new EditText(owner.requireContext());e.setSingleLine(true);e.setHint("QN1:T:… or QN1:A:…");e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(192)});dialog=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Enter pass code").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Verify",(d,i)->verify.accept(e.getText().toString().trim())).create();dialog.show();}
    private void verify(String value,String type,String org,String sid,String queue,BooleanSupplier valid,int g,Consumer<TokenModel> tokenAction,Consumer<AppointmentModel> visitAction){
        if(!active(valid,g))return;if(!PassPolicy.valid(value)||!value.startsWith("QN1:"+type+":")){toast("Invalid or wrong type of QueueNova pass.");return;}String id=value.substring(6);
        AlertDialog loading=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Verifying pass…").setMessage("Checking current server record and workspace.").setNegativeButton("Cancel",null).create();dialog=loading;loading.show();loading.setOnDismissListener(x->{if(dialog==loading)dialog=null;});
        if("T".equals(type))tokens.getToken(id).addOnCompleteListener(done->{if(dialog!=loading||!active(valid,g))return;loading.dismiss();RepositoryResult<TokenModel> r=done.isSuccessful()?done.getResult():null;TokenModel t=r!=null&&r.isSuccess()?r.getData():null;if(t==null||!id.equals(t.getTokenId())||!org.equals(t.getOrganizationId())||(sid!=null&&!sid.equals(t.getServiceId()))||(queue!=null&&!queue.equals(t.getQueueId()))||!PassPolicy.tokenActive(t.getStatus())){toast("Token unavailable, terminal or outside this workspace.");return;}confirm(t.getTokenNumber(),t.getVehicleLabel()+"\nStatus: "+t.getStatus(),valid,g,()->tokenAction.accept(t));});
        else visits.resolvePass(id).addOnCompleteListener(done->{if(dialog!=loading||!active(valid,g))return;loading.dismiss();RepositoryResult<AppointmentModel> r=done.isSuccessful()?done.getResult():null;AppointmentModel a=r!=null&&r.isSuccess()?r.getData():null;if(a==null||!id.substring(0,id.indexOf(':')).equals(a.getAppointmentId())||!org.equals(a.getOrganizationId())||(sid!=null&&!sid.equals(a.getServiceId()))||!"CONFIRMED".equals(a.getStatus())){toast("Appointment unavailable, already processed or outside this workspace.");return;}confirm("Verified appointment",a.getVehicleLabel()+"\nStatus: CONFIRMED",valid,g,()->visitAction.accept(a));});
    }
    private void confirm(String title,String body,BooleanSupplier valid,int g,Runnable manage){dialog=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(title).setMessage(body+"\nConfirm the vehicle and customer at reception before proceeding. A QR reference is not proof of identity.").setNegativeButton("Close",null).setPositiveButton("Manage",(d,i)->{if(active(valid,g))manage.run();}).create();dialog.show();}
}
