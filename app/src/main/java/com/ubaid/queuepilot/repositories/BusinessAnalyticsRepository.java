package com.ubaid.queuepilot.repositories;
import com.google.android.gms.tasks.*;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.analytics.AnalyticsReport;
import java.util.Objects;

/** Bounded, organization-scoped server queries. Every request respects the existing limit of 50. */
public final class BusinessAnalyticsRepository extends BaseRepository {
    private static final String[] COLLECTIONS={"tokens","scheduled_visits","counters","service_records","queues"};
    private static final int MAX_PAGES=5;
    public Task<RepositoryResult<AnalyticsReport>> load(String org,AnalyticsReport.Window window){
        String user=uid();if(user==null)return signedOut();if(!validIds(org)||window==null)return invalid();
        TaskCompletionSource<RepositoryResult<AnalyticsReport>> out=new TaskCompletionSource<>();
        page(org,user,new AnalyticsReport(window),0,0,null,out);return out.getTask();
    }
    private void page(String org,String user,AnalyticsReport report,int index,int pages,DocumentSnapshot last,TaskCompletionSource<RepositoryResult<AnalyticsReport>> out){
        if(!Objects.equals(user,uid())){out.setResult(sessionResult(user,null));return;}
        if(index==COLLECTIONS.length){out.setResult(sessionResult(user,report));return;}
        try {
            Query q=collection(COLLECTIONS[index]).whereEqualTo("organizationId",org);
            String timeField=index==0?"createdAt":index==1?"startTime":index==3?"completedAt":null;
            if(timeField!=null){
                q=q.whereGreaterThanOrEqualTo(timeField,new Timestamp(new java.util.Date(report.window.start)))
                    .whereLessThan(timeField,new Timestamp(new java.util.Date(report.window.end))).orderBy(timeField);
            }else if(index==4){
                q=q.whereGreaterThanOrEqualTo("serviceDate",report.window.days.get(0))
                    .whereLessThanOrEqualTo("serviceDate",report.window.days.get(report.window.days.size()-1)).orderBy("serviceDate");
            }else q=q.orderBy(FieldPath.documentId());
            q=q.limit(PAGE_LIMIT);
            if(last!=null)q=q.startAfter(last);
            q.get(Source.SERVER).addOnCompleteListener(done->{
                if(!Objects.equals(user,uid())){out.setResult(sessionResult(user,null));return;}
                if(!done.isSuccessful()){out.setResult(RepositoryErrorMapper.from(done.getException()));return;}
                try {
                    QuerySnapshot result=done.getResult();
                    if(result==null)throw new IllegalStateException("No data");
                    for(DocumentSnapshot d:result.getDocuments()){
                        if(!org.equals(d.getString("organizationId"))){report.invalid++;continue;}
                        try{switch(index){
                            case 0: report.token(d.getString("source"),d.getString("status"),time(d,"createdAt"),time(d,"serviceStartedAt"),time(d,"completedAt"));break;
                            case 1: report.visit(d.getString("status"),time(d,"startTime"));break;
                            case 2: report.bay(Boolean.TRUE.equals(d.getBoolean("isActive")),d.getString("status"),d.getString("currentTokenId")!=null);break;
                            case 3: report.history(time(d,"completedAt"));break;
                            case 4: report.queue(d.getString("serviceDate"),number(d,"lastIssuedNumber"),number(d,"completedCount"));break;
                        }}catch(RuntimeException invalid){report.invalid++;}
                    }
                    if(result.size()<PAGE_LIMIT)page(org,user,report,index+1,0,null,out);
                    else if(pages+1>=MAX_PAGES){report.partial=true;page(org,user,report,index+1,0,null,out);}
                    else page(org,user,report,index,pages+1,result.getDocuments().get(result.size()-1),out);
                }catch(RuntimeException e){out.setResult(RepositoryResult.failure(RepositoryError.INVALID_DATA,"Unable to calculate report."));}
            });
        }catch(RuntimeException e){out.setResult(RepositoryResult.failure(RepositoryError.INVALID_DATA,"Unable to request report."));}
    }
    private static long time(DocumentSnapshot d,String key){Timestamp t=d.getTimestamp(key);return t==null?-1:t.toDate().getTime();}
    private static long number(DocumentSnapshot d,String key){Long v=d.getLong(key);return v==null?-1:v;}
}
