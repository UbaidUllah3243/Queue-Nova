package com.ubaid.queuepilot.notifications;
import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import java.util.concurrent.TimeUnit;

public final class NovaAlertWorker extends Worker {
    public NovaAlertWorker(@NonNull Context c,@NonNull WorkerParameters p){super(c,p);}
    private static long time(DocumentSnapshot d,String field){Timestamp t=d.getTimestamp(field);return t==null?0:t.toDate().getTime();}
    private boolean valid(String uid){return !isStopped() && NovaAlerts.enabled(getApplicationContext(),uid) && uid.equals(FirebaseManager.getInstance().getCurrentUserId());}
    @NonNull @Override public Result doWork(){
        Context c=getApplicationContext();String uid=getInputData().getString("uid");
        if(uid==null||!valid(uid))return Result.success();
        try{
            FirebaseFirestore db=FirebaseManager.getInstance().getFirestore();
            DocumentSnapshot profile=Tasks.await(db.collection("users").document(uid).get(Source.SERVER),20,TimeUnit.SECONDS);
            if(!valid(uid)||!"CUSTOMER".equals(profile.getString("role"))||!"ACTIVE".equals(profile.getString("accountStatus"))||!FirebaseManager.getInstance().isEmailVerified())return Result.success();
            long now=System.currentTimeMillis();boolean changed=false;
            QuerySnapshot tokens=Tasks.await(db.collection("tokens").whereEqualTo("userId",uid).orderBy("createdAt",Query.Direction.DESCENDING).limit(50).get(Source.SERVER),25,TimeUnit.SECONDS);
            if(!valid(uid))return Result.success();
            for(DocumentSnapshot d:tokens){if(!uid.equals(d.getString("userId")))continue;String title=AlertPolicy.token(d.toObject(com.ubaid.queuepilot.models.TokenModel.class).effectiveAt(now),time(d,"completedAt"),now);if(title!=null)changed|=NovaAlerts.record(c,uid,"token:"+d.getId(),title);}
            if(changed)NovaAlerts.notifyUpdate(c,uid);
            QuerySnapshot visits=Tasks.await(db.collection("visits").whereEqualTo("userId",uid).orderBy("startTime",Query.Direction.DESCENDING).limit(50).get(Source.SERVER),25,TimeUnit.SECONDS);
            if(!valid(uid))return Result.success();changed=false;
            for(DocumentSnapshot d:visits){if(!uid.equals(d.getString("userId")))continue;String title=AlertPolicy.appointment(d.toObject(com.ubaid.queuepilot.models.AppointmentModel.class).effectiveAt(now),time(d,"startTime"),now);Timestamp version=d.getTimestamp("updatedAt");if(title!=null&&version!=null)changed|=NovaAlerts.record(c,uid,"visit:"+d.getId()+":"+version.getSeconds()+":"+version.getNanoseconds(),title);}
            if(changed)NovaAlerts.notifyUpdate(c,uid);return Result.success();
        }catch(Exception e){return valid(uid)&&getRunAttemptCount()<2?Result.retry():Result.success();}
    }
}
