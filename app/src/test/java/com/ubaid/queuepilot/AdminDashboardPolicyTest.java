package com.ubaid.queuepilot;
import com.ubaid.queuepilot.utils.AdminDashboardPolicy;
import org.junit.Test;
import static org.junit.Assert.*;
public class AdminDashboardPolicyTest {
 @Test public void ownScope() { assertTrue(AdminDashboardPolicy.inScope("a","a")); }
 @Test public void foreignScope() { assertFalse(AdminDashboardPolicy.inScope("a","b")); }
 @Test public void invalidScope() { assertFalse(AdminDashboardPolicy.inScope("a/b","a/b")); assertFalse(AdminDashboardPolicy.inScope(null,null)); }
 @Test public void staffMembership() { assertTrue(AdminDashboardPolicy.memberVisible("a","a","STAFF","staff")); }
 @Test public void invalidMembership() { assertFalse(AdminDashboardPolicy.memberVisible("a","b","ADMIN","user")); assertFalse(AdminDashboardPolicy.memberVisible("a","a","CUSTOMER","user")); }
 @Test public void boundedCount() { assertEquals("50 loaded (limit reached)",AdminDashboardPolicy.loadedCount(50)); assertEquals("Unavailable",AdminDashboardPolicy.loadedCount(51)); }
 @Test public void zeroCount() { assertEquals("0 loaded",AdminDashboardPolicy.loadedCount(0)); }
 @Test public void ratingBounds() { assertEquals("5/5",AdminDashboardPolicy.rating(5L)); assertEquals("Rating unavailable",AdminDashboardPolicy.rating(6L)); assertEquals("Rating unavailable",AdminDashboardPolicy.rating(null)); }
}
