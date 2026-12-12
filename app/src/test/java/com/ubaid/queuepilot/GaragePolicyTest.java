package com.ubaid.queuepilot;
import com.ubaid.queuepilot.utils.GaragePolicy;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
public class GaragePolicyTest {
    @Test public void cleanRegistration(){assertEquals("ABC-123",GaragePolicy.registration(" abc-123 "));}
    @Test public void validYear(){assertEquals(Long.valueOf(2020),GaragePolicy.year("2020",2026));}
    @Test public void futureYear(){assertNull(GaragePolicy.year("2028",2026));}
    @Test public void invalidYear(){assertNull(GaragePolicy.year("20x0",2026));}
    @Test public void validVehicle(){assertTrue(GaragePolicy.valid("Honda","City",2020L,"ABC-123","CAR","PETROL","",2026));}
    @Test public void invalidRegistration(){assertFalse(GaragePolicy.valid("Honda","City",2020L,"---","CAR","PETROL","",2026));}
    @Test public void invalidFuel(){assertFalse(GaragePolicy.valid("Honda","City",2020L,"ABC-123","CAR","UNKNOWN","",2026));}
    @Test public void emptyMake(){assertFalse(GaragePolicy.valid(" ","City",2020L,"ABC-123","CAR","PETROL","",2026));}
    @Test public void searchTerms(){assertTrue(GaragePolicy.matches("honda 123","Honda","ABC-123"));}
    @Test public void noSearchMatch(){assertFalse(GaragePolicy.matches("truck","Honda","City"));}
    @Test public void activeSelection(){assertTrue(GaragePolicy.selectable(true,"CAR",Arrays.asList("CAR","SUV")));}
    @Test public void archivedSelection(){assertFalse(GaragePolicy.selectable(false,"CAR",Arrays.asList("CAR")));}
    @Test public void unsupportedSelection(){assertFalse(GaragePolicy.selectable(true,"VAN",Arrays.asList("CAR")));}
}
