package com.ubaid.queuepilot.repositories;

import android.content.SharedPreferences;
import android.util.Base64;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.ubaid.queuepilot.firebase.CommandEndpoint;
import org.json.JSONObject;
import org.json.JSONArray;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Bearer-authenticated command boundary. Never substitute a direct SDK write on failure. */
public class CommandRepository extends BaseRepository {
    protected static Long millis(com.google.firebase.Timestamp value) {
        return value==null?null:value.toDate().getTime();
    }
    private static final ExecutorService IO = Executors.newFixedThreadPool(3);

    public Task<RepositoryResult<String>> submit(String action,Object... fields) {
        FirebaseUser actor = manager.getCurrentUser();
        if (actor==null) return signedOut();
        String endpoint=CommandEndpoint.address();
        if (endpoint==null) return failure(RepositoryError.PRECONDITION_FAILED,"Command service unavailable.");
        return Tasks.call(IO,()->send(actor,endpoint,action,fields));
    }
    protected Task<RepositoryResult<Void>> change(String action,Object... fields) {
        String owner=uid();
        return submit(action,fields).continueWith(t->{
            RepositoryResult<String> result=t.getResult();
            return result.isSuccess()?sessionResult(owner,null):RepositoryResult.failure(result.getError(),result.getMessage());
        });
    }
    private static synchronized String receipt(SharedPreferences store,String key) {
        String current=store.getString(key,null);
        if(current!=null)return current;
        String nonce=UUID.randomUUID().toString();
        if(!store.edit().putString(key,nonce).commit())throw new IllegalStateException("No durable request ID");
        return nonce;
    }
    private RepositoryResult<String> send(FirebaseUser actor,String endpoint,String action,Object[] fields) {
        HttpURLConnection http=null;
        try {
            JSONObject body=new JSONObject().put("action",action);
            for(int i=0;i<fields.length;i+=2){
                Object value=fields[i+1];
                if(value instanceof Collection)value=new JSONArray((Collection<?>)value);
                body.put((String)fields[i],value);
            }
            String key=Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(
                (actor.getUid()+"|"+body).getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
            SharedPreferences prefs=manager.getFirebaseApp().getApplicationContext()
                    .getSharedPreferences("queue_operations",0);
            String request=receipt(prefs,key);
            body.put("requestId",request);
            String bearer=Tasks.await(actor.getIdToken(false),12,TimeUnit.SECONDS).getToken();
            if(!actor.getUid().equals(uid())||bearer==null)return RepositoryResult.failure(
                    RepositoryError.SESSION_CHANGED,"Sign in again.");
            http=(HttpURLConnection)new URL(endpoint).openConnection();
            http.setInstanceFollowRedirects(false);
            http.setConnectTimeout(4000);
            http.setReadTimeout(15000);
            http.setRequestMethod("POST");
            http.setDoOutput(true);
            http.setRequestProperty("Content-Type","application/json");
            http.setRequestProperty("Authorization","Bearer "+bearer);
            try(OutputStream out=http.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            int code=http.getResponseCode();
            if(code!=200&&code!=409)throw new java.io.IOException();
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream input=code==200?http.getInputStream():http.getErrorStream()){
                byte[] chunk=new byte[512];
                for(int count;(count=input.read(chunk))!=-1;){
                    if(bytes.size()+count>8192)throw new java.io.IOException();
                    bytes.write(chunk,0,count);
                }
            }
            JSONObject reply=new JSONObject(bytes.toString("UTF-8"));
            if(code==200&&!reply.has("result"))throw new java.io.IOException();
            synchronized(CommandRepository.class) {
                // Clear on this worker before acknowledging, including across process death.
                if(request.equals(prefs.getString(key,null))&&!prefs.edit().remove(key).commit())
                    throw new java.io.IOException("Cannot persist acknowledgement");
            }
            if(code==200)return sessionResult(actor.getUid(),reply.getString("result"));
            String reason=reply.getString("error");
            RepositoryError error;
            try{error=RepositoryError.valueOf(reason);}catch(IllegalArgumentException ignored){error=RepositoryError.CONFLICT;}
            return RepositoryResult.failure(error,"Operation rejected ("+reason+"). Refresh and check eligibility.");
        } catch(Exception e) {
            if(e instanceof InterruptedException)Thread.currentThread().interrupt();
            return RepositoryResult.failure(RepositoryError.NETWORK,
                "Not confirmed. Check the connection and refresh before retrying the same request.");
        } finally {if(http!=null)http.disconnect();}
    }
}
