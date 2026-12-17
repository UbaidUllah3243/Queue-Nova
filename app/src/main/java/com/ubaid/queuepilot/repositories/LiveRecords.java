package com.ubaid.queuepilot.repositories;

import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.annotation.NonNull;
import java.util.function.Consumer;
import java.util.Objects;

/** View-lifecycle subscription. Cached and pending values are never confirmations. */
public final class LiveRecords implements DefaultLifecycleObserver, AutoCloseable {
    private final String uid;
    private final Query query;
    private final Consumer<RepositoryResult<QuerySnapshot>> observer;
    private ListenerRegistration registration;
    private final LifecycleOwner owner;
    private int generation;
    public LiveRecords(LifecycleOwner owner,Query query,Consumer<RepositoryResult<QuerySnapshot>> observer) {
        this.owner=owner;
        this.query=query.limit(50);
        this.observer=observer;
        uid=FirebaseManager.getInstance().getCurrentUserId();
        owner.getLifecycle().addObserver(this);
    }
    @Override public void onStart(@NonNull LifecycleOwner source) {
        int stamp=++generation;
        registration=query.addSnapshotListener(MetadataChanges.INCLUDE,(rows,error)->{
            if(stamp!=generation)return;
            if(uid==null||!Objects.equals(uid,FirebaseManager.getInstance().getCurrentUserId())) {
                close();
                observer.accept(RepositoryResult.failure(RepositoryError.SESSION_CHANGED,"Session changed."));
            } else if(error!=null)observer.accept(RepositoryErrorMapper.from(error));
            else if(rows==null||rows.getMetadata().isFromCache()||rows.getMetadata().hasPendingWrites())
                observer.accept(RepositoryResult.failure(RepositoryError.NETWORK,"Waiting for server confirmation."));
            else observer.accept(RepositoryResult.success(rows));
        });
    }
    @Override public void onStop(@NonNull LifecycleOwner source) {
        generation++;
        if(registration!=null)registration.remove();
        registration=null;
    }
    @Override public void onDestroy(@NonNull LifecycleOwner source){close();}
    @Override public void close(){onStop(owner);owner.getLifecycle().removeObserver(this);}
}
