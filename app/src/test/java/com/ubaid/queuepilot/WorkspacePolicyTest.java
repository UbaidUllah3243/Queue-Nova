package com.ubaid.queuepilot;

import com.ubaid.queuepilot.analytics.AnalyticsReport;
import com.ubaid.queuepilot.domain.Decisions;
import com.ubaid.queuepilot.notifications.AlertPolicy;
import com.ubaid.queuepilot.offline.CatalogSnapshot;
import com.ubaid.queuepilot.repositories.RepositoryError;
import com.ubaid.queuepilot.utils.AccountAccessPolicy;
import com.ubaid.queuepilot.utils.PassPolicy;
import com.ubaid.queuepilot.utils.CustomerDashboardPolicy;
import com.ubaid.queuepilot.utils.StaffDashboardPolicy;
import org.junit.Test;
import static org.junit.Assert.*;

public class WorkspacePolicyTest {
    @Test public void verifiedOrServingTokenCannotRequestAnotherPass() {
        assertTrue(PassPolicy.canPresentToken("WAITING", false));
        assertTrue(PassPolicy.canPresentToken("CALLED", false));
        assertFalse(PassPolicy.canPresentToken("CALLED", true));
        assertFalse(PassPolicy.canPresentToken("SERVING", false));
        assertFalse(PassPolicy.canPresentToken("COMPLETED", true));
        assertFalse(PassPolicy.canPresentToken(null, false));
    }

    @Test public void restorationRequiresCurrentIdentityRoleAndCenter() {
        for (String role : new String[]{"staff", "admin"}) {
            assertTrue(AccountAccessPolicy.restores("u", role, "A", "u", role, "A"));
            assertFalse(AccountAccessPolicy.restores("u", role, "B", "u", role, "A"));
            assertFalse(AccountAccessPolicy.restores("u", role, "A", "v", role, "A"));
            assertFalse(AccountAccessPolicy.restores("u", role, null, "u", role, null));
        }
        assertFalse(AccountAccessPolicy.restores("u", "staff", "A", "u", "admin", "A"));
        assertTrue(AccountAccessPolicy.restores("u", "customer", null, "u", "customer", null));
        assertFalse(AccountAccessPolicy.restores("u", "customer", null, "u", "staff", "A"));
        assertFalse(AccountAccessPolicy.restores("", "customer", null, "", "customer", null));
    }

    @Test public void catalogRequiresPublishedCapabilityForSelectedMode() {
        for (Boolean queue : new Boolean[]{true, false, null})
            for (Boolean visit : new Boolean[]{true, false, null}) {
                assertEquals(Boolean.TRUE.equals(queue), CustomerDashboardPolicy.offers("Join queue", queue, visit));
                assertEquals(Boolean.TRUE.equals(visit), CustomerDashboardPolicy.offers("Book visit", queue, visit));
                assertEquals(Boolean.TRUE.equals(queue) || Boolean.TRUE.equals(visit),
                        CustomerDashboardPolicy.offers("All", queue, visit));
            }
        assertFalse(CustomerDashboardPolicy.offers("removed", true, true));
    }

    @Test public void offlineCopySurvivesTransportFailureButNotAccessLoss() {
        for (RepositoryError error : new RepositoryError[]{RepositoryError.NETWORK, RepositoryError.RATE_LIMITED,
                RepositoryError.CANCELLED}) assertFalse(CatalogSnapshot.invalidateOn(error));
        for (RepositoryError error : new RepositoryError[]{RepositoryError.SESSION_CHANGED,
                RepositoryError.NOT_AUTHENTICATED, RepositoryError.PERMISSION_DENIED,
                RepositoryError.ACCOUNT_UNAVAILABLE}) assertTrue(CatalogSnapshot.invalidateOn(error));
    }

    @Test public void inboxRejectsMismatchedEventOwnerAndRecord() {
        for (String kind : new String[]{"VISIT","TOKEN"}) {
            assertTrue(AlertPolicy.linked("u","u","e","e",kind,"A","r","r"));
            assertFalse(AlertPolicy.linked("u","v","e","e",kind,"A","r","r"));
            assertFalse(AlertPolicy.linked("u","u","old","e",kind,"A","r","r"));
            assertFalse(AlertPolicy.linked("u","u","e","e",kind,"A","r","wrong"));
            assertFalse(AlertPolicy.linked("u","u","e","e",kind,"A","a/b","a/b"));
        }
        assertFalse(AlertPolicy.linked("u","u","e","e","unknown","A","r","r"));
    }

    @Test public void priorityStopsAtStartEvenDuringArrivalGrace() {
        long midnight = 1800039600000L;
        assertTrue(next("s", "CONFIRMED", midnight, midnight - 1));
        assertTrue(next("s", "CONFIRMED", midnight, midnight));
        assertFalse(next("s", "CONFIRMED", midnight, midnight + 1));
        assertFalse(next("other", "CONFIRMED", midnight, midnight - 1));
        assertFalse(next("s", "CANCELLED", midnight, midnight - 1));
        assertFalse(next("s", "CHECKED_IN", midnight, midnight - 1));
        assertEquals(Decisions.History.UPCOMING, Decisions.bucket(Decisions.visit("CONFIRMED", midnight, midnight + Decisions.LATE)));
        assertEquals(Decisions.History.PAST, Decisions.bucket(Decisions.visit("CONFIRMED", midnight, midnight + Decisions.LATE + 1)));
        assertEquals(Decisions.History.ACTIVE, Decisions.bucket(Decisions.visit("CHECKED_IN", midnight, midnight + Decisions.LATE + 1)));
    }

    private boolean next(String assignee, String stored, long start, long now) {
        return StaffDashboardPolicy.upcoming("A","wash","s","A","wash",assignee,stored,start,now);
    }

    @Test public void chartAndCsvReconcileAcrossKarachiWindows() {
        // Jan 1, 2027 00:00 in Karachi (Dec 31, 19:00 UTC).
        long start = 1798743600000L;
        for (int days : new int[]{1, 7, 30}) {
            AnalyticsReport report = new AnalyticsReport(new AnalyticsReport.Window(start + 3600000, days));
            assertEquals(start - (days - 1) * 86400000L, report.window.start);
            assertEquals("2027-01-01", report.window.days.get(days - 1));
            report.token("ONLINE","COMPLETED",start-60000,start-30000,start);
            report.token("WALK_IN","WAITING",start,0,0);
            report.visit("CHECKED_IN",start-30000);
            report.visit("CONFIRMED",start+3600000);
            report.bay(true,"BUSY",true);
            report.bay(true,"AVAILABLE",false);
            report.history(start);
            int cohort = days == 1 ? 1 : 2;
            assertEquals(cohort, report.issued);
            assertEquals(cohort, report.daily.values().stream().mapToInt(Integer::intValue).sum());
            assertEquals(1, report.tokensFinished);
            assertEquals(1, report.currentVisits);
            assertEquals(1, report.historyCompleted);
            assertTrue(report.exportable());
            for (String line : new String[]{"Issued 2027-01-01,1", "Tokens issued," + cohort,
                    "Completed token cohort," + (cohort-1), "Token completions by finish date,1",
                    "Current occupancy,50.0%", "Confirmed,1", "Checked in now,1"})
                assertTrue(line, report.csv().contains(line + "\r\n"));
        }
    }

    @Test public void missingServiceStartExcludesDurationButPreservesKnownCompletion() {
        AnalyticsReport report = new AnalyticsReport(new AnalyticsReport.Window(1800000000000L, 7));
        long day = report.window.start;
        report.token("ONLINE", "COMPLETED", day, -1, day + 60000);
        report.token("ONLINE", "COMPLETED", day - 86400000L, day - 60000, day);
        report.token("ONLINE", "CANCELLED", day - 7 * 86400000L, -1, -1);
        report.token("ONLINE", "CANCELLED", day - 7 * 86400000L - 1, -1, -1);
        assertEquals(2, report.precedingIssued);
        assertEquals(1, report.precedingCompleted);
        assertEquals(2, report.tokensFinished);
        assertEquals(1, report.completed);
        assertEquals(1, report.excludedDurations);
        assertEquals("N/A", report.avgService());
        assertTrue(report.exportable());
        assertTrue(report.csv().contains("Completed tokens excluded from duration,1"));
    }

    @Test public void incompleteOrCorruptReportsCannotBeExported() {
        AnalyticsReport report = new AnalyticsReport(new AnalyticsReport.Window(1800000000000L, 1));
        report.partial = true;
        assertFalse(report.exportable());
        report.partial = false;
        report.token("ONLINE","COMPLETED",report.window.start,0,0);
        report.visit("COMPLETED",report.window.start,0);
        report.visit("UNKNOWN",report.window.start);
        report.token("ONLINE","UNKNOWN",report.window.start,0,0);
        assertEquals(4, report.invalid);
        assertFalse(report.exportable());
    }
}
