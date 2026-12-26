package com.ubaid.queuepilot;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ubaid.queuepilot.ai.NovaClassifier;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class NovaModelInstrumentedTest {
    @Test public void exportedModelMatchesReference() throws Exception {
        try(NovaClassifier ai=new NovaClassifier(InstrumentationRegistry.getInstrumentation().getTargetContext())){
        assertPrediction(ai, "what is my token status", "TOKEN_STATUS", true, false);
        assertPrediction(ai, "kitna time reh gya meri turn main", "WAITING_TIME", true, false);
        assertPrediction(ai, "show my upcoming appointments", "APPOINTMENT_STATUS", false, false);
        assertPrediction(ai, "cancel my appointment", "CANCEL_APPOINTMENT", true, false);
        assertPrediction(ai, "which services are available", "SERVICE_LIST", false, false);
        assertPrediction(ai, "how much is an oil change", "SERVICE_PRICE", true, false);
        assertPrediction(ai, "show my registered vehicle", "VIEW_VEHICLES", true, false);
        assertPrediction(ai, "can you tell me about weather", "OUT_OF_DOMAIN", false, false);
        assertPrediction(ai, "hi how are you", "GREETING", true, false);
        assertPrediction(ai, "password bhol gya", "PASSWORD_RESET", true, false);
        assertPrediction(ai, "ＴＯＫＥＮ １２", "TOKEN_STATUS", false, false);
        assertPrediction(ai, "!!!", "OUT_OF_DOMAIN", false, false);
        }
    }
    private static void assertPrediction(NovaClassifier ai,String query,String expected,boolean accepted,boolean redirect){
        NovaClassifier.Decision result=ai.classify(query);
        assertEquals(query,expected,result.intent);
        assertEquals(query,accepted,result.accepted);
        assertEquals(query,redirect,result.redirect);
    }
}
