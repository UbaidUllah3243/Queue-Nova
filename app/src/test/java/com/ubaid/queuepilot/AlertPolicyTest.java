package com.ubaid.queuepilot;
import org.junit.Test;
import static org.junit.Assert.*;
import com.ubaid.queuepilot.notifications.AlertPolicy;
public class AlertPolicyTest {
 @Test public void called(){assertNotNull(AlertPolicy.token("CALLED",0,100));}
 @Test public void waiting(){assertNull(AlertPolicy.token("WAITING",0,100));}
 @Test public void complete(){assertNotNull(AlertPolicy.token("COMPLETED",100,200));}
 @Test public void oldComplete(){assertNull(AlertPolicy.token("COMPLETED",1,86400002L));}
 @Test public void due(){assertNotNull(AlertPolicy.appointment("CONFIRMED",3600001,1));}
 @Test public void early(){assertNull(AlertPolicy.appointment("CONFIRMED",3600002,1));}
 @Test public void expired(){assertNull(AlertPolicy.appointment("CONFIRMED",1,1));}
 @Test public void cancelled(){assertNull(AlertPolicy.appointment("CANCELLED",2,1));}
}
