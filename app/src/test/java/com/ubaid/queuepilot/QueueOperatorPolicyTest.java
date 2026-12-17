package com.ubaid.queuepilot;
import com.ubaid.queuepilot.utils.QueueOperatorPolicy;
import org.junit.Test;
import static org.junit.Assert.*;
public class QueueOperatorPolicyTest {
    @Test public void deterministicId(){assertEquals("org~service~2026-12-12",QueueOperatorPolicy.dailyId("org","service","2026-12-12"));}
    @Test(expected=IllegalArgumentException.class) public void ambiguousIdRejected(){QueueOperatorPolicy.dailyId("org~x","service","2026-12-12");}
    @Test(expected=IllegalArgumentException.class) public void badDateRejected(){QueueOperatorPolicy.dailyId("org","service","12-12-26");}
    @Test public void waitingCanCall(){assertTrue(QueueOperatorPolicy.canMove("WAITING","CALLED"));}
    @Test public void waitingCanCancel(){assertTrue(QueueOperatorPolicy.canMove("WAITING","CANCELLED"));}
    @Test public void cannotSkipCall(){assertFalse(QueueOperatorPolicy.canMove("WAITING","SERVING"));}
    @Test public void unverifiedCallCannotStart(){assertFalse(QueueOperatorPolicy.canMove("CALLED","SERVING"));}
    @Test public void calledCanNoShow(){assertTrue(QueueOperatorPolicy.canMove("CALLED","NO_SHOW"));}
    @Test public void servingCanComplete(){assertTrue(QueueOperatorPolicy.canMove("SERVING","COMPLETED"));}
    @Test public void terminalCannotReopen(){assertFalse(QueueOperatorPolicy.canMove("COMPLETED","WAITING"));}
    @Test public void closeRequiresEmptyLane(){assertFalse(QueueOperatorPolicy.canState("OPEN","CLOSED",0,"token",true));assertFalse(QueueOperatorPolicy.canState("OPEN","CLOSED",1,null,true));assertTrue(QueueOperatorPolicy.canState("PAUSED","CLOSED",0,null,false));}
    @Test public void resumeOnlyToday(){assertFalse(QueueOperatorPolicy.canState("PAUSED","OPEN",0,null,false));assertTrue(QueueOperatorPolicy.canState("PAUSED","OPEN",0,null,true));assertFalse(QueueOperatorPolicy.canState("CLOSED","OPEN",0,null,true));}
}
