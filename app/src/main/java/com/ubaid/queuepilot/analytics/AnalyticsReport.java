package com.ubaid.queuepilot.analytics;
import java.util.*;
import java.text.SimpleDateFormat;

/** Pure aggregate calculations. No private record identifiers are exported. */
public final class AnalyticsReport {
    public static final TimeZone ZONE=TimeZone.getTimeZone("Asia/Karachi");
    public static final class Window {
        public final long start,end,asOf; public final List<String> days;
        public Window(long now,int count){
            asOf=now;
            if(count<1||count>30)throw new IllegalArgumentException("Invalid range");
            Calendar c=Calendar.getInstance(ZONE);c.setTimeInMillis(now);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
            c.add(Calendar.DAY_OF_MONTH,1);end=c.getTimeInMillis();c.add(Calendar.DAY_OF_MONTH,-count);start=c.getTimeInMillis();
            List<String> d=new ArrayList<>();for(int i=0;i<count;i++){d.add(day(c.getTimeInMillis()));c.add(Calendar.DAY_OF_MONTH,1);}days=Collections.unmodifiableList(d);
        }
        public boolean contains(long time){return time>=start&&time<end;}
    }
    public static String day(long t){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setTimeZone(ZONE);return f.format(new Date(t));}
    public final Window window; public final Map<String,Integer> daily=new LinkedHashMap<>();
    public int currentWaiting,currentCalled,currentServing,currentVisits,expired,overdue,visitCancelled;
    public int tokensFinished,visitsFinished;
    public int precedingIssued, precedingCompleted, excludedDurations;
    public int issued,online,walkIn,other,completed,cancelled,noShow,waiting,serving,called;
    public int visits,confirmed,checkedIn,visitCompleted,visitNoShow,otherVisit;
    public int activeBays,occupiedBays,availableBays,inactiveBays,otherBays,historyCompleted;
    public long queueIssued,queueCompleted;
    public int waitSamples,serviceSamples; private double waitMinutes,serviceMinutes;
    public boolean partial; public int invalid;
    public AnalyticsReport(Window w){window=w;for(String d:w.days)daily.put(d,0);}
    public void token(String source,String status,long created,long started,long finished){
        if (status == null || "UNKNOWN".equals(status)) { invalid++; return; }
        boolean done = "COMPLETED".equals(status);
        if (done && (finished <= 0 || finished < created)) invalid++;
        // A historical record can establish a completion without a measured duration.
        // Separate missing samples from records whose outcome cannot be reconciled.
        if (created >= window.start - (window.end - window.start) && created < window.start) {
            precedingIssued++;
            if (done) precedingCompleted++;
        }
        if("WAITING".equals(status))currentWaiting++;
        if("CALLED".equals(status))currentCalled++;
        if("SERVING".equals(status))currentServing++;
        if("COMPLETED".equals(status)&&window.contains(finished))tokensFinished++;
        if(created<=0){invalid++;return;}if(!window.contains(created))return;
        if("EXPIRED".equals(status))expired++;
        issued++;String d=day(created);daily.put(d,daily.get(d)+1);
        if("ONLINE".equals(source))online++;else if("WALK_IN".equals(source))walkIn++;else other++;
        if("COMPLETED".equals(status))completed++;else if("CANCELLED".equals(status))cancelled++;else if("NO_SHOW".equals(status))noShow++;else if("WAITING".equals(status))waiting++;else if("CALLED".equals(status))called++;else if("SERVING".equals(status))serving++;
        if (done && (started < created || finished < started)) excludedDurations++;
        if(started>=created){waitMinutes+=(started-created)/60000.0;waitSamples++;}
        if("COMPLETED".equals(status)&&started>=created&&finished>=started){serviceMinutes+=(finished-started)/60000.0;serviceSamples++;}
    }
    public void visit(String status,long start){visit(status,start,0);}
    public void visit(String status,long start,long finished){
        if (status == null || "UNKNOWN".equals(status)) { invalid++; return; }
        if ("COMPLETED".equals(status) && finished <= 0) invalid++;
        if("CHECKED_IN".equals(status))currentVisits++;
        if("COMPLETED".equals(status)&&window.contains(finished))visitsFinished++;
        if(!Arrays.asList("CONFIRMED","CHECKED_IN","COMPLETED","NO_SHOW","CANCELLED","OVERDUE").contains(status))return;
        if(start<=0){invalid++;return;}if(!window.contains(start))return;visits++;
        if("OVERDUE".equals(status))overdue++;
        if("CANCELLED".equals(status))visitCancelled++;
        if("CONFIRMED".equals(status))confirmed++;else if("CHECKED_IN".equals(status))checkedIn++;else if("COMPLETED".equals(status))visitCompleted++;else if("NO_SHOW".equals(status))visitNoShow++;else otherVisit++;
    }
    public void bay(boolean active,String status,boolean occupied){if(!active){inactiveBays++;return;}activeBays++;if(occupied)occupiedBays++;else if("AVAILABLE".equals(status))availableBays++;else otherBays++;}
    public void history(long time){if(time<=0)invalid++;else if(window.contains(time))historyCompleted++;}
    public void queue(String day,long issued,long completed){if(!window.days.contains(day))return;if(issued<0||completed<0||issued>Integer.MAX_VALUE||completed>issued){invalid++;return;}queueIssued+=issued;queueCompleted+=completed;}
    public String avgWait(){return average(waitMinutes,waitSamples);}
    public String avgService(){return average(serviceMinutes,serviceSamples);}
    private static String average(double sum,int count){return count==0?"N/A":String.format(Locale.US,"%.1f",sum/count);}
    public String occupancy(){return activeBays==0?"N/A":String.format(Locale.US,"%.1f%%",100.0*occupiedBays/activeBays);}
    public boolean exportable() { return !partial && invalid == 0; }

    public String csv(){StringBuilder s=new StringBuilder("Metric,Value\r\n");
        add(s,"Period start",window.days.get(0));add(s,"Period end inclusive",window.days.get(window.days.size()-1));add(s,"Time zone","Asia/Karachi");add(s,"Coverage",partial||invalid>0?"Incomplete or invalid records":"All returned pages; non-atomic snapshot");
        add(s,"Prior period tokens issued",precedingIssued);
        add(s,"Prior period completed cohort",precedingCompleted);
        add(s,"Completed tokens excluded from duration",excludedDurations);
        add(s,"Waiting now",currentWaiting);add(s,"Called now",currentCalled);add(s,"Serving now",currentServing);
        add(s,"Checked in now",currentVisits);add(s,"Expired token cohort",expired);
        add(s,"Visits overdue",overdue);add(s,"Visits cancelled",visitCancelled);
        add(s,"Token completions by finish date",tokensFinished);add(s,"Visit completions by finish date",visitsFinished);
        add(s,"Tokens issued",issued);add(s,"Online",online);add(s,"Walk-in",walkIn);add(s,"Other source",other);add(s,"Completed token cohort",completed);add(s,"Cancelled token cohort",cancelled);add(s,"No-show token cohort",noShow);add(s,"Waiting token cohort",waiting);add(s,"Called token cohort",called);add(s,"Serving token cohort",serving);
        add(s,"Mean wait minutes",avgWait());add(s,"Wait samples",waitSamples);add(s,"Mean service minutes",avgService());add(s,"Service samples",serviceSamples);add(s,"Scheduled visits",visits);add(s,"Confirmed",confirmed);add(s,"Checked in",checkedIn);add(s,"Visit completed",visitCompleted);add(s,"Visit no-show",visitNoShow);add(s,"Registered service records completed",historyCompleted);add(s,"Queue daily issued totals",queueIssued);add(s,"Queue daily completed totals",queueCompleted);add(s,"Active bays now",activeBays);add(s,"Occupied bays now",occupiedBays);add(s,"Available bays now",availableBays);add(s,"Other active bay states now",otherBays);add(s,"Inactive bays now",inactiveBays);add(s,"Current occupancy",occupancy());add(s,"Invalid records",invalid);
        for(Map.Entry<String,Integer> e:daily.entrySet())add(s,"Issued "+e.getKey(),e.getValue());return s.toString();}
    private static void add(StringBuilder s,String k,Object v){s.append(k).append(',').append(v).append("\r\n");}
}
