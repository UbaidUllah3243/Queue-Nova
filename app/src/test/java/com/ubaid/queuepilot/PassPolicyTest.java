package com.ubaid.queuepilot;
import org.junit.Test;
import static org.junit.Assert.*;
import com.ubaid.queuepilot.utils.PassPolicy;
public class PassPolicyTest {
 private static final String ID="Abcdef1234567890XYZ9";
 @Test public void token(){assertTrue(PassPolicy.valid(PassPolicy.encode("T",ID)));}
 @Test public void visit(){String ref=PassPolicy.appointmentReference("bayA~1797120000000",1797000000L,123);assertEquals("QN1:A:"+ref,PassPolicy.encode("A",ref));assertTrue(PassPolicy.valid(PassPolicy.encode("A",ref)));assertFalse(PassPolicy.valid("QN1:A:"+ID));assertNotEquals(ref,PassPolicy.appointmentReference("bayA~1797120000000",1797000000L,124));}
 @Test public void malformed(){assertFalse(PassPolicy.valid("https://example.test"));assertFalse(PassPolicy.valid("QN1:T:../test"));assertFalse(PassPolicy.valid("QN1:X:"+ID));assertFalse(PassPolicy.valid(null));}
 @Test(expected=IllegalArgumentException.class) public void badId(){PassPolicy.encode("T","short");}
 @Test public void registration(){assertEquals("CAR • ABC-123",PassPolicy.label("CAR"," abc-123 "));}
 @Test(expected=IllegalArgumentException.class) public void badRegistration(){PassPolicy.label("CAR","---");}
 @Test(expected=IllegalArgumentException.class) public void badType(){PassPolicy.label("BUS","ABC-123");}
 @Test public void states(){assertTrue(PassPolicy.tokenActive("WAITING"));assertTrue(PassPolicy.tokenActive("CALLED"));assertTrue(PassPolicy.tokenActive("SERVING"));assertFalse(PassPolicy.tokenActive("COMPLETED"));assertFalse(PassPolicy.tokenActive(null));}
}
