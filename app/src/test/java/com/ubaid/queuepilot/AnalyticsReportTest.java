package com.ubaid.queuepilot;
import org.junit.Test;
import static org.junit.Assert.*;
import com.ubaid.queuepilot.analytics.AnalyticsReport;
public class AnalyticsReportTest {
 private AnalyticsReport report(){return new AnalyticsReport(new AnalyticsReport.Window(1797120000000L,7));}
 @Test public void range(){AnalyticsReport r=report();assertEquals(7,r.window.days.size());assertTrue(r.window.contains(r.window.start));assertFalse(r.window.contains(r.window.end));}
 @Test public void mix(){AnalyticsReport r=report();long t=r.window.start+1;r.token("ONLINE","COMPLETED",t,t+60000,t+180000);r.token("WALK_IN","WAITING",t,-1,-1);assertEquals(2,r.issued);assertEquals(1,r.online);assertEquals(1,r.walkIn);assertEquals("1.0",r.avgWait());assertEquals("2.0",r.avgService());}
 @Test public void empty(){AnalyticsReport r=report();assertEquals("N/A",r.avgWait());assertEquals("N/A",r.occupancy());}
 @Test public void exclude(){AnalyticsReport r=report();r.token("ONLINE","WAITING",r.window.start-1,-1,-1);assertEquals(0,r.issued);}
 @Test public void invalidTimes(){AnalyticsReport r=report();long t=r.window.start+1;r.token("ONLINE","COMPLETED",t,t-1,t);assertEquals(0,r.waitSamples);assertEquals(0,r.serviceSamples);}
 @Test public void visits(){AnalyticsReport r=report();r.visit("AVAILABLE",r.window.start);r.visit("COMPLETED",r.window.start);assertEquals(1,r.visits);assertEquals(1,r.visitCompleted);}
 @Test public void occupancy(){AnalyticsReport r=report();r.bay(true,"BUSY",true);r.bay(true,"AVAILABLE",false);r.bay(false,"INACTIVE",false);assertEquals("50.0%",r.occupancy());}
 @Test public void csv(){AnalyticsReport r=report();r.partial=true;assertTrue(r.csv().contains("Incomplete"));assertTrue(r.csv().contains("Metric,Value"));}
 @Test public void counters(){AnalyticsReport r=report();r.queue(r.window.days.get(0),4,2);assertEquals(4,r.queueIssued);assertEquals(2,r.queueCompleted);}
}
