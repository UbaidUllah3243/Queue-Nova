package com.ubaid.queuepilot;

import com.ubaid.queuepilot.utils.StaffDashboardPolicy;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class StaffDashboardPolicyTest {
    @Test public void assignedServiceAccepted() { assertTrue(StaffDashboardPolicy.assigned(Arrays.asList("oil","wash"),"oil")); }
    @Test public void unassignedServiceRejected() { assertFalse(StaffDashboardPolicy.assigned(Collections.singletonList("oil"),"wash")); }
    @Test public void missingAssignmentRejected() { assertFalse(StaffDashboardPolicy.assigned(null,"oil")); }
    @Test public void foreignOrganizationRejected() { assertFalse(StaffDashboardPolicy.scopedService("orgA",Collections.singletonList("oil"),"orgB","oil")); }
    @Test public void matchingScopeAccepted() { assertTrue(StaffDashboardPolicy.scopedService("orgA",Collections.singletonList("oil"),"orgA","oil")); }
    @Test public void invalidAndDuplicateIdsExcluded() { assertEquals(Arrays.asList("oil","wash"), StaffDashboardPolicy.visibleAssignments(Arrays.asList("oil",null,"oil","../bad","__x__","wash"))); }
    @Test public void capAssignments() { List<String> ids = new ArrayList<>(); for (int i=0;i<60;i++) ids.add("service"+i); assertEquals(50, StaffDashboardPolicy.visibleAssignments(ids).size()); }
    @Test public void serviceDayUsesOrganizationZone() { assertEquals("2026-12-13",StaffDashboardPolicy.serviceDay(1797105600000L,"Asia/Karachi")); }
    @Test public void invalidCountNotFabricated() { assertEquals("Unavailable",StaffDashboardPolicy.count(null)); assertEquals("Unavailable",StaffDashboardPolicy.count(-1L)); assertEquals("0",StaffDashboardPolicy.count(0L)); }
    @Test public void missingNameFallback() { assertEquals("Staff member",StaffDashboardPolicy.name(" ")); }
}
