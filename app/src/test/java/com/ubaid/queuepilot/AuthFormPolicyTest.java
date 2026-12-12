package com.ubaid.queuepilot;

import com.ubaid.queuepilot.utils.AuthFormPolicy;
import org.junit.Test;
import static org.junit.Assert.*;

public class AuthFormPolicyTest {
    @Test public void emptyPasswordScoresZero() { assertEquals(0, AuthFormPolicy.passwordScore("")); }
    @Test public void nullPasswordScoresZero() { assertEquals(0, AuthFormPolicy.passwordScore(null)); }
    @Test public void lowercasePasswordMeetsTwoRequirements() { assertEquals(2, AuthFormPolicy.passwordScore("abcdefgh")); }
    @Test public void completePasswordMeetsFiveRequirements() { assertEquals(5, AuthFormPolicy.passwordScore("NovaTest!42")); }
    @Test public void registrationRequiresMatchingPasswords() {
        assertFalse(AuthFormPolicy.canRegister("nova@example.com", "NovaTest!42", "NovaTest!43"));
    }
    @Test public void invalidEmailCannotRegister() {
        assertFalse(AuthFormPolicy.canRegister("nova", "NovaTest!42", "NovaTest!42"));
    }
    @Test public void validRegistration() {
        assertTrue(AuthFormPolicy.canRegister("nova@example.com", "NovaTest!42", "NovaTest!42"));
    }
}
