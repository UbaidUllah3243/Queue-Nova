package com.ubaid.queuepilot.ai;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.*;

/** Verifies every V19 label has a real role-aware explanation, friendly label, and offline guide. */
public class NovaKnowledgeTest {

    private static List<String> loadLabels() throws Exception {
        File file = new File("src/main/assets/nova/labels.json");
        if (!file.exists()) file = new File("app/src/main/assets/nova/labels.json");
        String json = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        List<String> labels = new ArrayList<>();
        Matcher m = Pattern.compile("\"([A-Z_]+)\"").matcher(json);
        while (m.find()) labels.add(m.group(1));
        return labels;
    }

    @Test
    public void allFortyLabelsHaveRichRoleAwareAnswersAndFriendlyLabels() throws Exception {
        List<String> labels = loadLabels();
        assertEquals(40, labels.size());
        String[] roles = {"CUSTOMER", "STAFF", "ADMIN"};
        for (String label : labels) {
            String friendly = NovaKnowledge.friendlyIntent(label);
            assertFalse("Blank friendly label for " + label, friendly.trim().isEmpty());
            assertFalse("Raw underscore leaked for " + label, friendly.contains("_"));
            for (String role : roles) {
                String explanation = NovaKnowledge.explainIntent(label, role);
                assertNotNull(explanation);
                assertTrue("Too short explanation for " + label + " (" + role + ")", explanation.length() >= 25);
                assertFalse("Generic fallback used for " + label + " (" + role + ")",
                        explanation.contains("Open the relevant workspace screen to view verified records"));
                String offline = NovaKnowledge.offlineGuide(label, role, Collections.emptyMap());
                assertTrue(offline.contains("live records"));
                assertTrue(offline.contains(explanation));
            }
        }
    }

    @Test
    public void topicQuestionsAnswerProductQueriesWithoutCapturingOod() {
        assertNotNull(NovaKnowledge.answerTopicQuestion("Who are you and what can you do?", "CUSTOMER"));
        assertNotNull(NovaKnowledge.answerTopicQuestion("How do I rate a completed service?", "CUSTOMER"));
        assertEquals("FEEDBACK", NovaKnowledge.answerTopicQuestion("Show customer feedback ratings", "ADMIN").destination);
        assertEquals("ANALYTICS", NovaKnowledge.answerTopicQuestion("Show business analytics reports", "ADMIN").destination);
        assertEquals("TEAM", NovaKnowledge.answerTopicQuestion("How do I manage team staff memberships?", "ADMIN").destination);
        assertEquals("AUDIT", NovaKnowledge.answerTopicQuestion("Where is the activity log?", "ADMIN").destination);
        assertEquals("ACCOUNT", NovaKnowledge.answerTopicQuestion("How do I switch to dark mode?", "CUSTOMER").destination);
        assertEquals("QUEUES", NovaKnowledge.answerTopicQuestion("How do I enter odometer km when completing a job?", "STAFF").destination);

        // Must NOT swallow out-of-domain or V19 ambiguous next-token prompts
        assertNull(NovaKnowledge.answerTopicQuestion("What is bitcoin price today?", "CUSTOMER"));
        assertNull(NovaKnowledge.answerTopicQuestion("Who won the cricket match?", "CUSTOMER"));
        assertNull(NovaKnowledge.answerTopicQuestion("Is my next token ready?", "CUSTOMER"));
        assertNull(NovaKnowledge.answerTopicQuestion("My AC is not working", "CUSTOMER"));
    }

    @Test
    public void welcomeAndHelpAreTailoredPerRole() {
        assertTrue(NovaKnowledge.welcomeMessage("CUSTOMER").contains("automotive"));
        assertTrue(NovaKnowledge.welcomeMessage("STAFF").contains("Staff"));
        assertTrue(NovaKnowledge.welcomeMessage("ADMIN").contains("Admin"));
        assertTrue(NovaKnowledge.helpMessage("ADMIN").contains("Analytics"));
        assertTrue(NovaKnowledge.helpMessage("STAFF").contains("Assigned Bays"));
        assertTrue(NovaKnowledge.helpMessage("CUSTOMER").contains("My Garage"));
    }
}
