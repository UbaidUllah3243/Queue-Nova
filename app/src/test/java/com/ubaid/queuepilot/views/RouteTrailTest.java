package com.ubaid.queuepilot.views;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ubaid.queuepilot.views.RouteTrailTest.Page.*;

public class RouteTrailTest {
    enum Page { HOME, SERVICES, VISITS, ACCOUNT, INBOX, AI }
    private final RouteTrail<Page> history = new RouteTrail<>(HOME);

    @Test public void sameDestinationRefreshDoesNotPushOrDiscardCaller() {
        history.visit(HOME, VISITS, true);
        history.visit(VISITS, ACCOUNT, false);
        history.visit(ACCOUNT, ACCOUNT, false);
        assertEquals(VISITS, history.back());
    }

    @Test public void restoredNestedBackUnwindsWithoutCycles() {
        history.visit(HOME, SERVICES, true);
        history.visit(SERVICES, AI, false);
        history.visit(AI, ACCOUNT, false);
        history.visit(ACCOUNT, INBOX, false);
        RouteTrail<Page> restored = new RouteTrail<>(HOME);
        restored.restore(history.save());
        Page current = INBOX;
        for (Page destination : new Page[]{ACCOUNT, AI, SERVICES, HOME}) {
            assertEquals(destination, restored.back());
            restored.visit(current, destination, destination == SERVICES || destination == HOME);
            current = destination;
        }
        assertTrue(restored.save().isEmpty());
    }

    @Test public void newPrimaryTabReturnsHome() {
        history.visit(HOME, VISITS, true);
        history.visit(VISITS, ACCOUNT, false);
        history.visit(ACCOUNT, SERVICES, true);
        assertEquals(HOME, history.back());
    }

    @Test public void obsoleteAndDuplicateRoutesCannotLoopOnRestore() {
        history.restore(Arrays.asList("HOME", "VISITS", "LEGACY", null, "VISITS"));
        assertEquals(Arrays.asList("HOME", "VISITS"), history.save());
        history.restore(null);
        assertEquals(HOME, history.back());
    }
}
