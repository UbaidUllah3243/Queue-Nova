package com.ubaid.queuepilot.fragments.shared;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.repositories.CommandRepository;
import java.util.Collections;
public final class NovaPassDialogs {
    private final Fragment owner;private AlertDialog dialog;private int generation;
    public NovaPassDialogs(Fragment owner){this.owner=owner;}
    private boolean issuing;
    public void close(){issuing=false;generation++;if(dialog!=null){dialog.dismiss();dialog=null;}}
    public void show(String type,String id,String description){
        if (issuing) return;
        close();if(!owner.isAdded()||owner.getView()==null)return;
        issuing=true;
        int stamp=generation;
        new CommandRepository().submit("pass","kind",type,"record",id).addOnCompleteListener(task->{
            if(stamp!=generation||!owner.isAdded()||owner.getView()==null)return;
            issuing=false;
            if(!task.isSuccessful()||!task.getResult().isSuccess()){
                Toast.makeText(owner.requireContext(),"Pass unavailable. Refresh the record.",Toast.LENGTH_LONG).show();
                return;
            }
            render("QN2:"+type+":"+task.getResult().getData(),description);
        });
    }
    private void render(String payload,String description){
        try{BitMatrix matrix=new QRCodeWriter().encode(payload,BarcodeFormat.QR_CODE,480,480,Collections.singletonMap(EncodeHintType.MARGIN,4));
            int w=matrix.getWidth(),h=matrix.getHeight();int[] pixels=new int[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++)pixels[y*w+x]=matrix.get(x,y)?Color.BLACK:Color.WHITE;
            Bitmap bitmap=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
            View view=owner.getLayoutInflater().inflate(R.layout.dialog_nova_pass,null,false);
            ((ImageView)view.findViewById(R.id.pass_image)).setImageBitmap(bitmap);
            ((TextView)view.findViewById(R.id.pass_description)).setText(description+"\nShow only to center staff. Expires in 10 minutes or when replaced or used.");
            ((TextView)view.findViewById(R.id.pass_code)).setText(payload);
            AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Nova Pass").setView(view).setPositiveButton("Close",null).create();dialog=d;d.setOnDismissListener(x->{if(dialog==d)dialog=null;});
            if (d.getWindow() != null) d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            d.show();
            com.ubaid.queuepilot.views.AtelierMotion.enter(view);
        }catch(Exception e){Toast.makeText(owner.requireContext(),"Unable to create QR pass",Toast.LENGTH_SHORT).show();}
    }
}
