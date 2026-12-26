package com.ubaid.queuepilot;
import org.junit.Test;
import static org.junit.Assert.*;
import com.ubaid.queuepilot.utils.JobCompletionPolicy;
public class JobCompletionPolicyTest {
 @Test public void acceptsOptionalOdometer(){assertTrue(JobCompletionPolicy.valid("",null));}
 @Test public void acceptsBounds(){assertTrue(JobCompletionPolicy.valid("Done",0L));assertTrue(JobCompletionPolicy.valid("Done",10_000_000L));}
 @Test public void rejectsOutOfRange(){assertFalse(JobCompletionPolicy.valid("",-1L));assertFalse(JobCompletionPolicy.valid("",10_000_001L));}
 @Test public void rejectsMissingOrOversizeNotes(){assertFalse(JobCompletionPolicy.valid(null,1L));assertFalse(JobCompletionPolicy.valid("x".repeat(1001),1L));}
}
