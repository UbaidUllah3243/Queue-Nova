package com.ubaid.queuepilot.repositories;

import androidx.lifecycle.LifecycleOwner;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.models.*;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Session-bound server cursor. Continue only with the page returned by this feed.
 * A live head change invalidates an accumulated screen list. Restart at first(). */
public final class RecordFeed<T> extends BaseRepository {
    private final String user;
    private final Query query;
    private final Class<T> model;
    public static final class Page<T> {
        public final List<T> items;
        private final DocumentSnapshot cursor;
        private final RecordFeed<T> feed;
        private Page(RecordFeed<T> feed,QuerySnapshot result) {
            this.feed=feed;
            items=Collections.unmodifiableList(result.toObjects(feed.model));
            cursor=result.size()<PAGE_LIMIT?null:result.getDocuments().get(result.size()-1);
        }
        public boolean mayHaveMore(){return cursor!=null;}
        public Task<RepositoryResult<Page<T>>> next(){
            if(cursor==null)return feed.invalid();
            return feed.page(feed.query.startAfter(cursor));
        }
    }

    private RecordFeed(String path,Class<T> model,String date) {
        user=uid();
        this.model=model;
        query=collection(path).whereEqualTo("userId",user).orderBy(date, Query.Direction.DESCENDING);
    }
    private RecordFeed(String path, Class<T> model, String field, String value, String order) {
        user = uid();
        this.model = model;
        Query base = collection(path).whereEqualTo("userId", user);
        if (field != null) base = base.whereEqualTo(field, value);
        query = order == null ? base : base.orderBy(order, Query.Direction.DESCENDING);
    }

    public static RecordFeed<ServiceRecordModel> history(String vehicle) {
        return new RecordFeed<>("service_records", ServiceRecordModel.class, "vehicleId", vehicle, "completedAt");
    }

    public static RecordFeed<VehicleModel> garage() {
        return new RecordFeed<>("vehicles", VehicleModel.class, null, null, null);
    }

    public static RecordFeed<TokenModel> tokens(){return new RecordFeed<>("tokens",TokenModel.class,"createdAt");}
    public static RecordFeed<AppointmentModel> visits(){return new RecordFeed<>("visits",AppointmentModel.class,"startTime");}
    public static RecordFeed<NotificationModel> inbox(){return new RecordFeed<>("notifications",NotificationModel.class,"createdAt");}
    public Task<RepositoryResult<Page<T>>> first(){return page(query);}
    private Task<RepositoryResult<Page<T>>> page(Query q) {
        if(user==null||!Objects.equals(uid(),user))return signedOut();
        return adapt(q.limit(PAGE_LIMIT).get(Source.SERVER),this::convert);
    }
    private RepositoryResult<Page<T>> convert(QuerySnapshot rows) {
        if(rows.getMetadata().isFromCache()||rows.getMetadata().hasPendingWrites())
            return RepositoryResult.failure(RepositoryError.NETWORK,"Waiting for server confirmation.");
        try{return sessionResult(user,new Page<>(this,rows));}
        catch(RuntimeException e){return RepositoryResult.failure(RepositoryError.INVALID_DATA,"Invalid record.");}
    }
    public LiveRecords observe(LifecycleOwner owner,Consumer<RepositoryResult<Page<T>>> sink) {
        if(user==null||!Objects.equals(uid(),user))throw new IllegalStateException("Start a new signed-in feed");
        return new LiveRecords(owner,query,r->sink.accept(r.isSuccess()?convert(r.getData()):
                RepositoryResult.failure(r.getError(),r.getMessage())));
    }
}
