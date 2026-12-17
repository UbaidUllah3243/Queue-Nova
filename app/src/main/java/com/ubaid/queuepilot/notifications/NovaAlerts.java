package com.ubaid.queuepilot.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.*;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.R;
import org.json.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;

public final class NovaAlerts {
    private static final String CHANNEL="nova_service_updates", PERIODIC="nova-alerts-periodic", NOW="nova-alerts-now";
    private static final int NOTICE_ID=7441;
    private NovaAlerts() {}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("nova_alerts_private",Context.MODE_PRIVATE);}
    public static boolean enabled(Context c,String uid){return uid!=null && uid.equals(prefs(c).getString("owner",null));}
    public static boolean allowed(Context c){return NotificationManagerCompat.from(c).areNotificationsEnabled() && (Build.VERSION.SDK_INT<33 || ContextCompat.checkSelfPermission(c,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);}
    public static synchronized void enable(Context c,String uid){
        if(uid==null || !uid.equals(FirebaseManager.getInstance().getCurrentUserId()))return;
        if(!enabled(c,uid)){disable(c);prefs(c).edit().putString("owner",uid).apply();}
        Constraints network=new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        Data data=new Data.Builder().putString("uid",uid).build();
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(PERIODIC,ExistingPeriodicWorkPolicy.KEEP,new PeriodicWorkRequest.Builder(NovaAlertWorker.class,15,TimeUnit.MINUTES).setConstraints(network).setInputData(data).build());
        refresh(c,uid);
    }
    public static void refresh(Context c,String uid){
        if(!enabled(c,uid))return;
        WorkManager.getInstance(c).enqueueUniqueWork(NOW,ExistingWorkPolicy.KEEP,new OneTimeWorkRequest.Builder(NovaAlertWorker.class).setInputData(new Data.Builder().putString("uid",uid).build()).setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build());
    }
    public static synchronized void disable(Context c){
        prefs(c).edit().clear().apply();
        WorkManager w=WorkManager.getInstance(c);w.cancelUniqueWork(PERIODIC);w.cancelUniqueWork(NOW);
        NotificationManagerCompat.from(c).cancel(NOTICE_ID);
    }
    private static JSONArray load(Context c){try{return new JSONArray(prefs(c).getString("events","[]"));}catch(JSONException e){return new JSONArray();}}
    private static String digest(String value){try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}catch(Exception e){throw new IllegalStateException(e);}}
    public static final class Entry {public final String key,title;public final long time;public final boolean read;Entry(JSONObject o){key=o.optString("key");title=o.optString("title");time=o.optLong("time");read=o.optBoolean("read");}}
    public static synchronized List<Entry> entries(Context c,String uid){List<Entry> list=new ArrayList<>();if(!enabled(c,uid))return list;JSONArray a=load(c);for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)list.add(new Entry(o));}return list;}
    public static synchronized void markRead(Context c,String uid,String key){if(!enabled(c,uid))return;JSONArray a=load(c);for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&key.equals(o.optString("key")))try{o.put("read",true);}catch(JSONException ignored){}}prefs(c).edit().putString("events",a.toString()).apply();}
    static synchronized boolean record(Context c,String uid,String reference,String title){
        if(!enabled(c,uid)||!uid.equals(FirebaseManager.getInstance().getCurrentUserId()))return false;
        String key=digest(reference+":"+title);JSONArray previous=load(c);for(int i=0;i<previous.length();i++){JSONObject o=previous.optJSONObject(i);if(o!=null&&key.equals(o.optString("key")))return false;}
        JSONArray next=new JSONArray();try{next.put(new JSONObject().put("key",key).put("title",title).put("time",System.currentTimeMillis()).put("read",false));}catch(JSONException e){return false;}
        for(int i=0;i<Math.min(previous.length(),99);i++)next.put(previous.optJSONObject(i));
        prefs(c).edit().putString("events",next.toString()).apply();return true;
    }
    static synchronized void notifyUpdate(Context c,String uid){
        if(!enabled(c,uid)||!uid.equals(FirebaseManager.getInstance().getCurrentUserId())||!allowed(c))return;
        if(Build.VERSION.SDK_INT>=26){NotificationManager m=c.getSystemService(NotificationManager.class);m.createNotificationChannel(new NotificationChannel(CHANNEL,"Service updates",NotificationManager.IMPORTANCE_DEFAULT));}
        Intent launch=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());if(launch==null)return;
        launch.putExtra("queue_inbox", true);
        launch.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap=PendingIntent.getActivity(c,0,launch,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        try{NotificationManagerCompat.from(c).notify(NOTICE_ID,new NotificationCompat.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("QueueNova update").setContentText("Open Notifications to review your service updates.").setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(tap).build());}catch(SecurityException ignored){}
    }
}
