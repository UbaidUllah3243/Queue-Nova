package com.ubaid.queuepilot.analytics;

import org.junit.Test;
import static org.junit.Assert.*;

public class OperationalMetricsTest {
    private final AnalyticsReport report=new AnalyticsReport(new AnalyticsReport.Window(1800000000000L,1));
    private final long day=report.window.start;
    @Test public void priorDayCompletionIsNotIssuedToday(){
        report.token("ONLINE","COMPLETED",day-4000,day-100,day);
        assertEquals(1,report.tokensFinished);
        assertEquals(0,report.completed);
        assertEquals(0,report.issued);
    }
    @Test public void priorDayInProgressIsStillCurrent(){
        report.token("ONLINE","SERVING",day-4000,day-100,0);
        report.visit("CHECKED_IN",day-4500);
        assertEquals(1,report.currentServing);
        assertEquals(1,report.currentVisits);
        assertEquals(0,report.visits);
    }
    @Test public void stableVisitHasDistinctOutcomeAndCompletionWindows(){
        report.visit("CANCELLED",day+1);
        report.visit("OVERDUE",day);
        report.visit("COMPLETED",day-4000,day+1);
        report.visit("COMPLETED",day+1,report.window.end);
        assertEquals(1,report.visitsFinished);
        assertEquals(1,report.overdue);
        assertEquals(1,report.visitCancelled);
        assertEquals(3,report.visits);
    }
    @Test public void independentWashLedgerSeparatesAllThreeWindows(){
        report.token("ONLINE","COMPLETED",day-80000,day-40000,day+40000);
        report.token("ONLINE","SERVING",day-10000,day-1000,0);
        report.token("ONLINE","WAITING",day+1,0,0);
        report.token("ONLINE","CANCELLED",day+2,0,0);
        report.token("WALK_IN","COMPLETED",day+3,day+60,day+120000);
        report.bay(true,"BUSY",true);
        report.bay(true,"BUSY",true);
        report.visit("CHECKED_IN",day-10000);
        report.visit("CONFIRMED",day+1800000);
        report.visit("OVERDUE",day-3600000);
        assertEquals(3,report.issued);
        assertEquals(2,report.tokensFinished);
        assertEquals(1,report.completed);
        assertEquals(1,report.currentWaiting);
        assertEquals(1,report.currentServing);
        assertEquals(2,report.occupiedBays);
        assertEquals(0,report.availableBays);
        assertEquals(1,report.currentVisits);
        assertEquals(1,report.confirmed);
        assertEquals(0,report.invalid);
        report.token("ONLINE","UNKNOWN",0,0,0);
        assertEquals(1,report.invalid);
    }
}
