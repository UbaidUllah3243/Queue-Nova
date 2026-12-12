package com.ubaid.queuepilot;
import com.ubaid.queuepilot.utils.CatalogManagementPolicy;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class CatalogManagementPolicyTest {
    @Test public void exactPaisa(){assertEquals(Long.valueOf(250050),CatalogManagementPolicy.price("2500.50"));}
    @Test public void zeroPrice(){assertEquals(Long.valueOf(0),CatalogManagementPolicy.price("0"));}
    @Test public void rejectExtraDecimals(){assertNull(CatalogManagementPolicy.price("2.001"));}
    @Test public void rejectNegative(){assertNull(CatalogManagementPolicy.price("-1"));}
    @Test public void rejectOverMaximum(){assertNull(CatalogManagementPolicy.price("1000000.01"));}
    @Test public void durationBounds(){assertEquals(Long.valueOf(480),CatalogManagementPolicy.integer("480",5,480));assertNull(CatalogManagementPolicy.integer("481",5,480));}
    @Test public void invalidTypes(){assertFalse(CatalogManagementPolicy.vehicleTypes(Arrays.asList("CAR","CAR")));assertFalse(CatalogManagementPolicy.vehicleTypes(Arrays.asList("PLANE")));}
    @Test public void validTypes(){assertTrue(CatalogManagementPolicy.vehicleTypes(Arrays.asList("CAR","SUV")));}
    @Test public void organizationValid(){assertTrue(CatalogManagementPolicy.organization("Nova Garage","","Test Road","+92 300 1234567"));}
    @Test public void organizationInvalid(){assertFalse(CatalogManagementPolicy.organization("  ","","Test Road",""));assertFalse(CatalogManagementPolicy.organization("Garage","","Test Road","abc"));}
    @Test public void serviceValid(){assertTrue(CatalogManagementPolicy.service("Oil change","","Maintenance",250000L,30L,20L,Arrays.asList("CAR"),true,false,true));}
    @Test public void activeNeedsMethod(){assertFalse(CatalogManagementPolicy.service("Oil change","","Maintenance",250000L,30L,20L,Arrays.asList("CAR"),false,false,true));assertTrue(CatalogManagementPolicy.service("Oil change","","Maintenance",250000L,30L,20L,Arrays.asList("CAR"),false,false,false));}
}
