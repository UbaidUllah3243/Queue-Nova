import com.ubaid.queuepilot.utils.JobCompletionPolicy;
import com.ubaid.queuepilot.utils.QueueOperatorPolicy;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import com.ubaid.queuepilot.analytics.AnalyticsReport;

/** No Android SDK or network required; this only exercises pure Java policies. */
public class PolicySmoke {
    private static int n;
    static void verify(boolean condition,String label){
        if(!condition)throw new AssertionError(label);n++;System.out.println("PASS "+label);
    }
    public static void main(String[] args){
        verify(JobCompletionPolicy.valid("",null),"Optional odometer");
        verify(JobCompletionPolicy.valid("Inspected",0L),"Zero odometer");
        verify(JobCompletionPolicy.valid("Inspected",10000000L),"Odometer upper boundary");
        verify(!JobCompletionPolicy.valid("",-1L),"Reject negative odometer");
        verify(!JobCompletionPolicy.valid("",10000001L),"Reject excessive odometer");
        verify(!JobCompletionPolicy.valid(null,42L),"Reject null notes");
        verify(!JobCompletionPolicy.valid("x".repeat(1001),42L),"Reject oversized notes");
        verify(QueueOperatorPolicy.canMove("SERVING","COMPLETED"),"Serving can finish");
        verify(!QueueOperatorPolicy.canMove("WAITING","COMPLETED"),"Waiting cannot skip to completion");
        verify(!QueueOperatorPolicy.canMove("COMPLETED","SERVING"),"Terminal token cannot reopen");
        verify(QueueCustomerPolicy.capacity(9L,10L),"Capacity available");
        verify(!QueueCustomerPolicy.capacity(10L,10L),"Capacity closed");
        AnalyticsReport report=new AnalyticsReport(new AnalyticsReport.Window(1797120000000L,1));
        verify(report.window.days.size()==1,"One-day report");
        verify(report.window.contains(report.window.start)&&!report.window.contains(report.window.end),"Half-open date range");
        long start=report.window.start;
        report.token("ONLINE","COMPLETED",start,start+60000,start+180000);
        report.token("WALK_IN","WAITING",start-1,-1,-1);
        verify(report.issued==1&&report.completed==1,"Historic records excluded");
        verify(report.avgWait().equals("1.0")&&report.avgService().equals("2.0"),"Average timing");
        System.out.println(n+" checks passed");
    }
}
