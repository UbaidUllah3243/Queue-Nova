package com.ubaid.queuepilot;

import com.ubaid.queuepilot.domain.BusinessClock;
import static com.ubaid.queuepilot.domain.Decisions.*;
import static org.junit.Assert.*;
import org.junit.Test;
import java.util.Arrays;

public class DecisionsTest {
    private final long start=1800000000000L;
    @Test public void clockRollsAtCenterMidnight() {
        BusinessClock clock=new BusinessClock("Asia/Karachi",()->start);
        long k=clock.midnight(clock.now(),1);
        assertEquals(clock.day(start),clock.day(k-1));
        assertNotEquals(clock.day(start),clock.day(k));
        assertEquals(k,clock.midnight(k,0));
    }
    @Test(expected=IllegalArgumentException.class) public void unknownZone(){new BusinessClock("typo",()->start);}
    @Test public void expiryBoundary(){
        for(String state:Arrays.asList("WAITING","CALLED")){
            assertEquals(state,token(state,false,start,start-1));
            assertEquals("EXPIRED",token(state,false,start,start));
            assertEquals("EXPIRED",token(state,false,start,start+1));
        }
    }
    @Test public void overnightHolders(){
        for(String state:Arrays.asList("CALLED","SERVING")) assertEquals(state,token(state,true,start,start+86400000));
        assertEquals("CHECKED_IN",visit("CHECKED_IN",start,start+86400000));
    }
    @Test public void terminalWins(){
        for(String state:Arrays.asList("EXPIRED","COMPLETED","MISSED","NO_SHOW","CANCELLED")){
            assertEquals(state,token(state,true,start,start+1));
            assertEquals(Proof.INACTIVE,proof(true,state,start,start,start+1,true,false,true));
            assertFalse(tokenTransition(state,"COMPLETED",true,true));
        }
    }
    @Test public void queueArrival(){
        assertFalse(tokenTransition("CALLED","SERVING",false,true));
        assertTrue(tokenTransition("CALLED","ARRIVAL_VERIFIED",false,true));
        assertFalse(tokenTransition("CALLED","ARRIVAL_VERIFIED",true,true));
        assertFalse(tokenTransition("CALLED","NO_SHOW",true,true));
        assertTrue(tokenTransition("CALLED","SERVING",true,true));
    }
    @Test public void queueForbiddenEdges(){
        assertFalse(tokenTransition("WAITING","SERVING",false,false));
        assertFalse(tokenTransition("CALLED","CANCELLED",false,true));
        assertFalse(tokenTransition("SERVING","COMPLETED",true,false));
        assertFalse(tokenTransition("CALLED","COMPLETED",true,true));
        assertTrue(tokenTransition("SERVING","COMPLETED",true,true));
    }
    @Test public void arrivalEdges(){
        for(long delta:new long[]{-EARLY-1,-EARLY,-EARLY+1,LATE-1,LATE,LATE+1}) {
            boolean valid=delta>=-EARLY && delta<=LATE;
            assertEquals(valid,visitTransition("CONFIRMED","CHECKED_IN",start,start+3600000,start+delta,true,false));
            assertEquals(valid,proof(true,"CONFIRMED",start,start+delta,start+3600000,false,false,true)==Proof.ELIGIBLE);
        }
    }
    @Test public void visitsAreStable(){
        assertEquals("OVERDUE",visit("CONFIRMED",start,start+LATE+1));
        assertEquals(History.PAST,bucket("OVERDUE"));
        assertEquals(History.ACTIVE,bucket("CHECKED_IN"));
        assertEquals(History.UPCOMING,bucket("CONFIRMED"));
        assertFalse(visitTransition("CHECKED_IN","CANCELLED",start,start+1,start,true,true));
        assertTrue(visitTransition("CHECKED_IN","COMPLETED",start,start+1,start,false,true));
        assertFalse(visitTransition("CONFIRMED","CHECKED_IN",start,start+1,start,false,false));
    }
    @Test public void missedWindow(){
        assertFalse(visitTransition("CONFIRMED","NO_SHOW",start,start+300000,start+300000,true,false));
        assertTrue(visitTransition("CONFIRMED","NO_SHOW",start,start+300000,start+LATE+1,true,false));
    }
    @Test public void passExpiryOrWrongRevision(){
        assertEquals(Proof.INACTIVE,proof(true,"CALLED",0,start,start,false,false,true));
        assertEquals(Proof.INACTIVE,proof(true,"CALLED",0,start,start+1,false,true,true));
        assertEquals(Proof.INACTIVE,proof(true,"CALLED",0,start,start+1,false,false,false));
        assertEquals(Proof.DENIED,proof(false,"CALLED",0,start,start+1,false,false,true));
        assertEquals(Proof.ALREADY_USED,proof(true,"CALLED",0,start,start+1,true,false,true));
    }
    @Test public void intervalBoundaries(){
        assertFalse(overlaps(1,3,3,4)); assertTrue(overlaps(1,3,2,4)); assertTrue(overlaps(1,5,2,3));
    }
    @Test(expected=IllegalArgumentException.class) public void invalidInterval(){overlaps(1,1,2,3);}
    @Test public void exactCategories(){
        assertTrue(compatible(Arrays.asList(" car ","SUV"),"Car"));
        assertFalse(compatible(Arrays.asList("CARGO"),"CAR"));
        assertFalse(compatible(Arrays.asList("VAN"),"AN"));
    }
    @Test public void assignmentScope(){
        assertFalse(owns(null,null));
        for(String id:Arrays.asList("s1","s2",null))
            assertEquals("s1".equals(id),operator("STAFF","s1","a","a",Arrays.asList("x"),"x",id,true));
        assertFalse(operator("ADMIN","a","a","b",null,"x",null,true));
        assertFalse(operator("ADMIN","a","a","a",null,"x",null,false));
    }
    @Test public void staleAndBusy(){
        assertFalse(editable(false,1,2,2));assertFalse(editable(false,0,1,2));
        assertFalse(editable(true,0,2,2));assertTrue(editable(false,0,2,2));
    }
    @Test public void priorities(){
        assertTrue(priority("CALLED",true,true,true)<priority("WAITING",false,true,true));
        assertEquals(Integer.MAX_VALUE,priority("OVERDUE",false,true,true));
        assertEquals(Integer.MAX_VALUE,priority("CALLED",true,false,true));
    }
}
