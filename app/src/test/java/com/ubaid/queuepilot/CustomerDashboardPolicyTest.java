package com.ubaid.queuepilot;
import com.ubaid.queuepilot.utils.CustomerDashboardPolicy;
import org.junit.Test;
import static org.junit.Assert.*;
public class CustomerDashboardPolicyTest {
    @Test public void searchIgnoresCase() { assertTrue(CustomerDashboardPolicy.matches(" OIL ", "Oil change")); }
    @Test public void searchHandlesMissingFields() { assertFalse(CustomerDashboardPolicy.matches("brake", null, "wash")); }
    @Test public void emptySearchMatches() { assertTrue(CustomerDashboardPolicy.matches(" ", (String)null)); }
    @Test public void priceUsesMinorUnits() { assertEquals("PKR 2500", CustomerDashboardPolicy.price(250000L, "PKR")); }
    @Test public void fractionalPrice() { assertEquals("PKR 12.35", CustomerDashboardPolicy.price(1235L, "PKR")); }
    @Test public void invalidPrice() { assertEquals("Price unavailable", CustomerDashboardPolicy.price(-1L, "PKR")); }
    @Test public void tokenStatus() { assertTrue(CustomerDashboardPolicy.activeToken("SERVING")); assertFalse(CustomerDashboardPolicy.activeToken("CANCELLED")); }
    @Test public void upcomingOnlyConfirmed() { assertTrue(CustomerDashboardPolicy.upcoming("CONFIRMED", 100, 50)); assertFalse(CustomerDashboardPolicy.upcoming("CANCELLED", 100, 50)); assertFalse(CustomerDashboardPolicy.upcoming("CONFIRMED", 10, 50)); }
}
