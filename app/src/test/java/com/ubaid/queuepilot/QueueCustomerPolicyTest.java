package com.ubaid.queuepilot;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import org.junit.Test;
import static org.junit.Assert.*;
public class QueueCustomerPolicyTest {
 @Test public void pakistanDate(){assertEquals("1970-01-02",QueueCustomerPolicy.today(19L*60*60*1000));}
 @Test public void number(){assertEquals("Q-7",QueueCustomerPolicy.number(7));}
 @Test(expected=IllegalArgumentException.class) public void invalidNumber(){QueueCustomerPolicy.number(0);}
 @Test public void capacity(){assertTrue(QueueCustomerPolicy.capacity(3L,4L));assertFalse(QueueCustomerPolicy.capacity(4L,4L));assertFalse(QueueCustomerPolicy.capacity(null,4L));}
 @Test public void earlierBound(){assertEquals(2,QueueCustomerPolicy.earlierBound(8L,3L));assertEquals(0,QueueCustomerPolicy.earlierBound(1L,5L));}
 @Test public void unavailable(){assertEquals(-1,QueueCustomerPolicy.earlierBound(1L,0L));assertEquals(-1,QueueCustomerPolicy.workload(3L,4L,null));}
 @Test public void workload(){assertEquals(60,QueueCustomerPolicy.workload(4L,3L,30L));}
 @Test public void contentionChanged(){assertTrue(QueueCustomerPolicy.countersChanged(0L,0L,1L,1L));assertTrue(QueueCustomerPolicy.countersChanged(3L,2L,3L,1L));}
 @Test public void unchangedOrInvalidCountersDoNotRetry(){assertFalse(QueueCustomerPolicy.countersChanged(1L,1L,1L,1L));assertFalse(QueueCustomerPolicy.countersChanged(1L,1L,0L,0L));assertFalse(QueueCustomerPolicy.countersChanged(null,1L,1L,1L));assertFalse(QueueCustomerPolicy.countersChanged(1L,1L,1L,-1L));}
 @Test public void cancellation(){assertTrue(QueueCustomerPolicy.cancellable("WAITING"));assertFalse(QueueCustomerPolicy.cancellable("CALLED"));assertFalse(QueueCustomerPolicy.cancellable("SERVING"));}
}
