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
    private void manual(Consumer<String> verify){EditText e=new EditText(owner.requireContext());e.setSingleLine(true);e.setHint("QN2:T:… or QN2:A:…");e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(192)});dialog=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Enter pass code").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Verify",(d,i)->verify.accept(e.getText().toString().trim())).create();dialog.show();}
    private final CommandRepository commands=new CommandRepository();

    private void verify(String value,String type,String org,String sid,String queue,BooleanSupplier valid,
                        int g,Consumer<TokenModel> tokenAction,Consumer<AppointmentModel> visitAction){
        if(!active(valid,g))return;
        if(value==null||!value.matches("QN2:[AT]:[a-f0-9]{48}")||!value.startsWith("QN2:"+type+":")){
            toast("Invalid pass or wrong type.");return;
        }
        String code=value.substring(6);
        commands.submit("inspect","kind",type,"code",code,"org",org,"sid",sid,"queue",queue)
            .addOnCompleteListener(done->{
                if(!active(valid,g))return;
                if(!done.isSuccessful()||!done.getResult().isSuccess()){
                    toast("Pass unavailable. Check assignment, expiry and arrival time.");return;
                }
                String id=done.getResult().getData();
                Consumer<Long> redeem=revision->commands.submit("redeem","kind",type,"code",code,"org",org,
                        "sid",sid,"queue",queue,"record",id,"revision",revision).addOnCompleteListener(result->{
                    if(!active(valid,g))return;
                    if(!result.isSuccessful()||!result.getResult().isSuccess()){
                        toast("Arrival unconfirmed. Refresh before retrying.");return;
                    }
                    toast("Arrival confirmed");
                    load(type,id,valid,g,tokenAction,visitAction);
                });
                load(type,id,valid,g,
                    t->confirm(t.getTokenNumber(),t.getVehicleLabel(),valid,g,()->redeem.accept(t.getRevision())),
                    a->confirm("Appointment",a.getVehicleLabel(),valid,g,()->redeem.accept(a.getRevision())));
            });
    }
    private void load(String type,String id,BooleanSupplier valid,int g,Consumer<TokenModel> tokenAction,
                      Consumer<AppointmentModel> visitAction){
        if("T".equals(type))tokens.getToken(id).addOnCompleteListener(t->{
            if(!active(valid,g))return;
            if(t.isSuccessful()&&t.getResult().isSuccess())tokenAction.accept(t.getResult().getData());
            else toast("Refresh the queue.");
        });
        else visits.getAppointment(id).addOnCompleteListener(t->{
            if(!active(valid,g))return;
            if(t.isSuccessful()&&t.getResult().isSuccess())visitAction.accept(t.getResult().getData());
            else toast("Refresh bookings.");
        });
    }
    private void confirm(String title,String body,BooleanSupplier valid,int g,Runnable manage){dialog=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(title).setMessage(body+"\nConfirm the vehicle and customer at reception before proceeding. A QR reference is not proof of identity.").setNegativeButton("Close",null).setPositiveButton("Confirm arrival",(d,i)->{if(active(valid,g))manage.run();}).create();dialog.show();}
}
