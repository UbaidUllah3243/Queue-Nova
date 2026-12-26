package com.ubaid.queuepilot.ai;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class NovaDialogueTest {

    private static NovaDialogue.Classifier stubClassifier(String intent, boolean accepted, boolean redirect, String... choices) {
        return text -> new NovaClassifier.Decision(intent, accepted, redirect, Arrays.asList(choices), accepted ? 0.9 : 0.3, accepted ? 0.6 : 0.05);
    }

    @Test
    public void v19AmbiguousNextTokenClarifiesQueuePositionAndTokenStatus() {
        NovaDialogue d = new NovaDialogue(stubClassifier("TOKEN_STATUS", true, false, "TOKEN_STATUS", "QUEUE_POSITION"));
        NovaDialogue.Response r = d.respond("is my next token ready");
        assertEquals(NovaDialogue.Mode.CLARIFY, r.mode);
        assertEquals(Arrays.asList("QUEUE_POSITION", "TOKEN_STATUS"), r.intents);
        assertFalse(r.executionPerformed);

        NovaDialogue.Response roman = d.respond("mera agla token kya hai");
        assertEquals(NovaDialogue.Mode.CLARIFY, roman.mode);
        assertEquals(Arrays.asList("QUEUE_POSITION", "TOKEN_STATUS"), roman.intents);
    }

    @Test
    public void classifierDecideRespectsThresholdsMarginOodAndNan() {
        String[] labels = {"TOKEN_STATUS", "QUEUE_POSITION", "OUT_OF_DOMAIN"};
        NovaClassifier.Decision accepted = NovaClassifier.decide(
                "what is my token status", new float[]{0.80f, 0.15f, 0.05f}, labels, 0.55, 0.25, 0.40, 0.15);
        assertTrue(accepted.accepted);
        assertFalse(accepted.redirect);
        assertEquals("TOKEN_STATUS", accepted.intent);

        NovaClassifier.Decision lowMargin = NovaClassifier.decide(
                "status", new float[]{0.58f, 0.40f, 0.02f}, labels, 0.55, 0.25, 0.40, 0.15);
        assertFalse(lowMargin.accepted);
        assertFalse(lowMargin.redirect);

        NovaClassifier.Decision ood = NovaClassifier.decide(
                "random topic", new float[]{0.10f, 0.10f, 0.80f}, labels, 0.55, 0.25, 0.40, 0.15);
        assertFalse(ood.accepted);
        assertTrue(ood.redirect);
        assertFalse(ood.choices.contains("OUT_OF_DOMAIN"));

        NovaClassifier.Decision nan = NovaClassifier.decide(
                "broken", new float[]{Float.NaN, 0.0f, 0.0f}, labels, 0.55, 0.25, 0.40, 0.15);
        assertFalse(nan.accepted);
        assertFalse(nan.redirect);
    }

    @Test
    public void negationDiscardsPendingOrRequestedAction() {
        NovaDialogue d = new NovaDialogue(stubClassifier("CANCEL_APPOINTMENT", true, false, "CANCEL_APPOINTMENT"));
        NovaDialogue.Response r1 = d.respond("don't cancel my appointment");
        assertEquals(NovaDialogue.Mode.DISCARD, r1.mode);
        assertTrue(r1.intents.isEmpty());
        assertFalse(r1.confirmationRequired);
        assertFalse(r1.executionPerformed);

        NovaDialogue.Response r2 = d.respond("rehne do book mat karo");
        assertEquals(NovaDialogue.Mode.DISCARD, r2.mode);
        assertFalse(d.hasPendingDraft());
    }

    @Test
    public void externalTopicsRedirectAndMixedScopeClarifies() {
        NovaDialogue d = new NovaDialogue(stubClassifier("SERVICE_LIST", false, false, "SERVICE_LIST"));
        NovaDialogue.Response r1 = d.respond("can you tell me about weather");
        assertEquals(NovaDialogue.Mode.REDIRECT, r1.mode);
        assertEquals(Collections.singletonList("OUT_OF_DOMAIN"), r1.intents);

        NovaDialogue.Response follow = d.respond("especially which one");
        assertEquals(NovaDialogue.Mode.REDIRECT, follow.mode);

        NovaDialogue.Response mixed = d.respond("tell me cricket score and car booking");
        assertEquals(NovaDialogue.Mode.CLARIFY, mixed.mode);
        assertEquals(Arrays.asList("SERVICE_LIST", "BOOK_APPOINTMENT"), mixed.intents);
    }

    @Test
    public void vehicleEditDraftConflictCheckAndSessionRecall() {
        NovaDialogue d = new NovaDialogue(stubClassifier("EDIT_VEHICLE", true, false, "EDIT_VEHICLE"));
        NovaDialogue.Response conflict = d.respond("change car color black white");
        assertEquals(NovaDialogue.Mode.CLARIFY, conflict.mode);

        NovaDialogue.Response color = d.respond("vehicle color black kar do");
        assertEquals(NovaDialogue.Mode.DRAFT_ACTION, color.mode);
        assertEquals(Collections.singletonList("EDIT_VEHICLE"), color.intents);
        assertEquals("black", color.entities.get("requested_color"));
        assertTrue(color.confirmationRequired);
        assertFalse(color.executionPerformed);

        NovaDialogue.Response year = d.respond("model year 2021 kardo");
        assertEquals(NovaDialogue.Mode.DRAFT_ACTION, year.mode);
        assertEquals("black", year.entities.get("requested_color"));
        assertEquals(2021, year.entities.get("requested_model_year"));

        NovaDialogue.Response recall = d.respond("maine konsa color rakkhnay ka bola tha");
        assertEquals(NovaDialogue.Mode.RECALL_REQUEST, recall.mode);
        assertEquals("black", recall.entities.get("previously_requested_color"));

        NovaDialogue.Response verify = d.respond("vehicle registration update ho gai ha ya ni");
        assertEquals(NovaDialogue.Mode.VERIFY_RECORD, verify.mode);
        assertEquals(Collections.singletonList("VIEW_VEHICLES"), verify.intents);
    }

    @Test
    public void multiIntentSplittingAndEntityExtraction() {
        NovaDialogue d = new NovaDialogue(stubClassifier("CENTER_ADDRESS", true, false, "CENTER_ADDRESS"));
        NovaDialogue.Response contact = d.respond("address de do aur contact info bhi");
        assertEquals(NovaDialogue.Mode.MULTI_PLAN, contact.mode);
        assertEquals(Arrays.asList("CENTER_ADDRESS", "CENTER_CONTACT"), contact.intents);

        NovaDialogue.Response bookEvening = d.respond("book appointments of car repair check available services by 4 in evening");
        assertEquals(NovaDialogue.Mode.MULTI_PLAN, bookEvening.mode);
        assertEquals(Arrays.asList("SLOT_AVAILABILITY", "BOOK_APPOINTMENT"), bookEvening.intents);
        assertEquals(Collections.singletonList("16:00"), bookEvening.entities.get("time_candidates"));
        assertTrue(bookEvening.confirmationRequired);
        assertFalse(bookEvening.executionPerformed);

        NovaDialogue.Response renew = d.respond("my token has expired how to renew");
        assertEquals(NovaDialogue.Mode.MULTI_PLAN, renew.mode);
        assertEquals(Arrays.asList("TOKEN_STATUS", "JOIN_QUEUE"), renew.intents);

        NovaDialogue.Response split = d.respond("tyre price and appointment status");
        assertEquals(NovaDialogue.Mode.MULTI_PLAN, split.mode);
        assertEquals(Arrays.asList("SERVICE_PRICE", "APPOINTMENT_STATUS"), split.intents);
    }

    @Test
    public void multiTurnQueueAndBookingContextFollowUps() {
        NovaDialogue d = new NovaDialogue(text -> {
            if (text.contains("token")) {
                return new NovaClassifier.Decision("TOKEN_STATUS", true, false, Collections.singletonList("TOKEN_STATUS"));
            }
            return new NovaClassifier.Decision("BOOK_APPOINTMENT", true, false, Collections.singletonList("BOOK_APPOINTMENT"));
        });

        NovaDialogue.Response r1 = d.respond("what is my token status");
        assertEquals(NovaDialogue.Mode.READ_OR_EXPLAIN, r1.mode);

        NovaDialogue.Response wait = d.respond("kitni dair lagegi");
        assertEquals(NovaDialogue.Mode.CONTEXT_QUERY, wait.mode);
        assertEquals(Collections.singletonList("WAITING_TIME"), wait.intents);

        NovaDialogue.Response ahead = d.respond("how many ahead");
        assertEquals(NovaDialogue.Mode.CONTEXT_QUERY, ahead.mode);
        assertEquals(Collections.singletonList("QUEUE_POSITION"), ahead.intents);

        NovaDialogue.Response slots = d.respond("available slots for oil change tomorrow");
        assertEquals(NovaDialogue.Mode.READ_OR_EXPLAIN, slots.mode);
        assertEquals(Collections.singletonList("SLOT_AVAILABILITY"), slots.intents);
        assertEquals(Collections.singletonList("oil change"), slots.serviceCandidates());
        assertEquals("tomorrow", slots.entities.get("requested_day_text"));

        NovaDialogue.Response period = d.respond("what about morning");
        assertEquals(NovaDialogue.Mode.CONTEXT_QUERY, period.mode);
        assertEquals(Collections.singletonList("SLOT_AVAILABILITY"), period.intents);
        assertEquals("morning", period.entities.get("requested_period"));
    }

    @Test
    public void symptomClarificationAndV16OptionConfirmDiscardResetFlow() {
        NovaDialogue d = new NovaDialogue(stubClassifier("SERVICE_LIST", false, false, "SERVICE_LIST", "SERVICE_COMPATIBILITY", "BOOK_APPOINTMENT"));

        NovaDialogue.Response fault = d.respond("ac is not working");
        assertEquals(NovaDialogue.Mode.CLARIFY, fault.mode);
        assertEquals(Arrays.asList("SERVICE_COMPATIBILITY", "SERVICE_LIST", "BOOK_APPOINTMENT"), fault.intents);
        assertEquals(Collections.singletonList("AC service"), fault.serviceCandidates());

        NovaDialogue.Response pick = d.respond("option 3");
        assertEquals(NovaDialogue.Mode.DRAFT_ACTION, pick.mode);
        assertEquals(Collections.singletonList("BOOK_APPOINTMENT"), pick.intents);
        assertTrue(d.hasPendingDraft());

        NovaDialogue.Response confirm = d.respond("confirm");
        assertEquals(NovaDialogue.Mode.REVIEW_REQUIRED, confirm.mode);
        assertEquals(Collections.singletonList("BOOK_APPOINTMENT"), confirm.intents);
        assertFalse(confirm.executionPerformed);
        assertFalse(d.hasPendingDraft());

        NovaDialogue.Response noDraftConfirm = d.respond("confirm");
        assertEquals(NovaDialogue.Mode.CLARIFY, noDraftConfirm.mode);

        d.respond("car wash");
        assertEquals(3, d.currentOptions().size());
        NovaDialogue.Response discard = d.respond("no");
        assertEquals(NovaDialogue.Mode.DISCARD, discard.mode);
        assertTrue(d.currentOptions().isEmpty());

        NovaDialogue.Response reset = d.respond("start over");
        assertEquals(NovaDialogue.Mode.RESET, reset.mode);
    }

    @Test
    public void explainPreviousAndHistoryCountRange() {
        NovaDialogue d = new NovaDialogue(stubClassifier("TOKEN_HISTORY", true, false, "TOKEN_HISTORY"));
        NovaDialogue.Response hist = d.respond("recent 5 to 10 tokens");
        assertEquals(NovaDialogue.Mode.READ_OR_EXPLAIN, hist.mode);
        assertEquals(Arrays.asList(5, 10), hist.entities.get("history_count_range"));

        NovaDialogue.Response explain = d.respond("explain in detail");
        assertEquals(NovaDialogue.Mode.EXPLAIN_PREVIOUS, explain.mode);
        assertEquals(Collections.singletonList("TOKEN_HISTORY"), explain.intents);
    }
}
