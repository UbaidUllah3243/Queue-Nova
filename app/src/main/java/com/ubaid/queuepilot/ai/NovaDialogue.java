package com.ubaid.queuepilot.ai;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java port of the V14/V16/V18/V19 session-local dialogue planner.
 * Keeps multi-turn topic/entity context, negation & OOD safety guards, multi-intent
 * splitting, clarification choice handling, and draft review state.
 * Never executes writes directly (executionPerformed is always false).
 */
public final class NovaDialogue {

    @FunctionalInterface
    public interface Classifier {
        NovaClassifier.Decision classify(String text);
    }

    public enum Mode {
        READ_OR_EXPLAIN,
        DRAFT_ACTION,
        MULTI_PLAN,
        CLARIFY,
        REDIRECT,
        RESET,
        DISCARD,
        REVIEW_REQUIRED,
        CONTEXT_QUERY,
        EXPLAIN_PREVIOUS,
        RECALL_REQUEST,
        VERIFY_RECORD
    }

    public static final class Response {
        public final Mode mode;
        public final List<String> intents;
        public final String message;
        public final Map<String, Object> entities;
        public final boolean confirmationRequired;
        public final boolean executionPerformed;

        Response(Mode mode, List<String> intents, String message, Map<String, Object> entities, boolean confirmationRequired) {
            this.mode = mode;
            this.intents = Collections.unmodifiableList(new ArrayList<>(intents));
            this.message = message == null ? "" : message;
            this.entities = Collections.unmodifiableMap(new LinkedHashMap<>(entities));
            this.confirmationRequired = confirmationRequired;
            this.executionPerformed = false;
        }

        public List<String> serviceCandidates() {
            Object v = entities.get("service_candidates");
            if (v instanceof List<?>) {
                List<String> out = new ArrayList<>();
                for (Object item : (List<?>) v) if (item != null) out.add(String.valueOf(item));
                return out;
            }
            return Collections.emptyList();
        }
    }

    private static final class Draft {
        final List<String> intents;
        final Map<String, Object> entities;

        Draft(List<String> intents, Map<String, Object> entities) {
            this.intents = new ArrayList<>(intents);
            this.entities = new LinkedHashMap<>(entities);
        }
    }

    public static final Set<String> WRITES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "JOIN_QUEUE", "CANCEL_TOKEN", "BOOK_APPOINTMENT", "RESCHEDULE_APPOINTMENT",
            "CANCEL_APPOINTMENT", "REGISTER_VEHICLE", "EDIT_VEHICLE", "REMOVE_VEHICLE",
            "REMINDER_SETTINGS", "PASSWORD_RESET"
    )));

    private static final Set<String> QUEUE_GROUP = new HashSet<>(Arrays.asList(
            "TOKEN_STATUS", "QUEUE_POSITION", "WAITING_TIME", "JOIN_QUEUE", "TOKEN_HISTORY", "CANCEL_TOKEN"
    ));
    private static final Set<String> VEHICLE_GROUP = new HashSet<>(Arrays.asList(
            "VIEW_VEHICLES", "EDIT_VEHICLE", "REGISTER_VEHICLE", "REMOVE_VEHICLE"
    ));
    private static final Set<String> BOOKING_GROUP = new HashSet<>(Arrays.asList(
            "BOOK_APPOINTMENT", "APPOINTMENT_STATUS", "SLOT_AVAILABILITY", "RESCHEDULE_APPOINTMENT", "APPOINTMENT_HISTORY"
    ));
    private static final Set<String> SERVICE_GROUP = new HashSet<>(Arrays.asList(
            "SERVICE_LIST", "SERVICE_COMPATIBILITY", "SERVICE_PRICE", "SERVICE_DURATION", "SERVICE_STATUS"
    ));

    private static final Set<String> RESET_PHRASES = new HashSet<>(Arrays.asList(
            "start over", "reset conversation", "clear chat", "new conversation"
    ));
    private static final Set<String> CONFIRM_PHRASES = new HashSet<>(Arrays.asList(
            "yes", "confirm", "haan", "han", "proceed", "ok", "okay"
    ));
    private static final Set<String> DISCARD_PHRASES = new HashSet<>(Arrays.asList(
            "no", "nahi", "never mind", "cancel request", "cancel draft", "nah"
    ));

    private static final Map<String, Pattern> V18_SERVICES = new LinkedHashMap<>();
    private static final Map<String, Pattern> V14_SERVICES = new LinkedHashMap<>();

    static {
        V18_SERVICES.put("AC service", Pattern.compile("\\b(?:ac|air conditioning|cooling)\\b"));
        V18_SERVICES.put("tyres", Pattern.compile("\\b(?:tyres?|tires?|puncture)\\b"));
        V18_SERVICES.put("brakes", Pattern.compile("\\bbrakes?\\b"));
        V18_SERVICES.put("car wash", Pattern.compile("\\b(?:car wash|washing)\\b"));
        V18_SERVICES.put("engine tuning", Pattern.compile("\\b(?:engine tuning|tune up)\\b"));
        V18_SERVICES.put("oil change", Pattern.compile("\\boil chang\\w*\\b"));
        V18_SERVICES.put("bodywork", Pattern.compile("\\b(?:denting|painting|bodywork)\\b"));
        V18_SERVICES.put("alignment", Pattern.compile("\\balignment\\b"));

        V14_SERVICES.put("oil change", Pattern.compile("\\boil chang\\w*\\b"));
        V14_SERVICES.put("car wash", Pattern.compile("\\b(?:car|vehicle) wash\\b"));
        V14_SERVICES.put("car repair", Pattern.compile("\\b(?:car|vehicle) repair\\b"));
        V14_SERVICES.put("modification", Pattern.compile("\\bmodification\\b"));
        V14_SERVICES.put("tyres", Pattern.compile("\\btyres?\\b"));
        V14_SERVICES.put("mirrors", Pattern.compile("\\bmirrors?\\b"));
    }

    private static final String COLORS_GROUP = "black|white|red|blue|silver|grey|gray|green|brown|yellow|orange|beige|maroon";
    private static final Pattern COLOR_TOKEN = Pattern.compile("\\b(" + COLORS_GROUP + ")\\b");
    private static final Pattern OPTION_NUM = Pattern.compile("(?:option )?([1-3])");
    private static final Pattern V18_YEAR = Pattern.compile("\\b(?:model\\s+year|model|year)\\s+(?:(?:b|bhi|to|is)\\s+)*((?:19|20)\\d{2})\\b");
    private static final Pattern V14_COLOR = Pattern.compile("\\b(?:color|colour|rang)\\s+(black|white|red|blue|silver|grey|gray|green|brown)\\b");
    private static final Pattern V14_YEAR = Pattern.compile("\\b(?:model|year)\\s+((?:19|20)\\d{2})\\b");
    private static final Pattern V14_TIME = Pattern.compile("\\b(1[0-2]|[1-9])(?:\\s*:\\s*([0-5][0-9]))?\\s*(am|pm|in the morning|in morning|in the evening|in evening)\\b");
    private static final Pattern V14_COUNTS = Pattern.compile("\\b(?:recent|last|latest)\\s+(\\d+)(?:\\s+to\\s+(\\d+))?\\s+tokens?\\b");
    private static final Pattern DAY_PATTERN = Pattern.compile("\\b(today|tomorrow|kal|aj|aaj|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b");
    private static final Pattern PERIOD_PATTERN = Pattern.compile("\\b(morning|subha|subah|afternoon|dopahar|dupehar|evening|shaam|sham)\\b");

    private final Classifier classifier;
    private String lastIntent;
    private String topic;
    private List<String> serviceCandidates = new ArrayList<>();
    private String requestedDay;
    private String requestedPeriod;
    private boolean outOfScope;
    private final Map<String, Object> requested = new LinkedHashMap<>();
    private List<String> options = new ArrayList<>();
    private Draft draft;

    public NovaDialogue(Classifier classifier) {
        this.classifier = Objects.requireNonNull(classifier, "classifier");
    }

    public static boolean isWriteIntent(String intent) {
        return intent != null && WRITES.contains(intent);
    }

    public static String normalize(String text) {
        if (text == null) return "";
        List<String> tokens = NovaVectorizer.tokens(text);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(tokens.get(i));
        }
        return sb.toString();
    }

    public static String label(String intent) {
        return intent == null ? "" : intent.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    public synchronized void reset() {
        lastIntent = null;
        topic = null;
        serviceCandidates = new ArrayList<>();
        requestedDay = null;
        requestedPeriod = null;
        outOfScope = false;
        requested.clear();
        options = new ArrayList<>();
        draft = null;
    }

    public synchronized List<String> currentOptions() {
        return Collections.unmodifiableList(new ArrayList<>(options));
    }

    public synchronized boolean hasPendingDraft() {
        return draft != null;
    }

    public synchronized Response respond(String text) {
        String raw = text == null ? "" : text;
        String s = normalize(raw);

        // V19 guard: ambiguous next-token references can mean queue position or own token status.
        if (has(s, "\\b(?:next|agla|agli)\\b")
                && has(s, "\\b(?:token|ticket|number|numbr)\\b")
                && has(s, "\\b(?:my|mine|mera|meri|me|i)\\b")
                && !has(s, "\\b(?:book|join|cancel|delete|remove|history|qr|when|time|minutes|dair)\\b")) {
            draft = null;
            options = new ArrayList<>(Arrays.asList("QUEUE_POSITION", "TOKEN_STATUS"));
            return new Response(
                    Mode.CLARIFY,
                    options,
                    "Do you mean whether your turn is next, or the number/status of your own token?",
                    Collections.emptyMap(),
                    false);
        }

        // V18 explicit reset, confirmation, discard, or option selection -> V16 state machine.
        if (RESET_PHRASES.contains(s)
                || CONFIRM_PHRASES.contains(s)
                || DISCARD_PHRASES.contains(s)
                || OPTION_NUM.matcher(s).matches()
                || matchesOptionLabel(s)) {
            Response r = respondV16(raw, s);
            if ((r.mode == Mode.DRAFT_ACTION || r.mode == Mode.READ_OR_EXPLAIN) && !r.intents.isEmpty()) {
                updateTopic(r.intents);
            }
            return r;
        }

        // V18 negation applies to pending/requested action, not a real cancellation.
        boolean stop = has(s, "\\b(?:rehne do|rehnay do|leave it|forget it|never mind|changed my mind|choro|chhor do)\\b");
        boolean neg = has(s, "\\b(?:book na|booking na|don t book|do not book|dont book|not book|book mat|cancel mat|cancel na|don t cancel|do not cancel|dont cancel)\\b");
        if ((stop && neg) || (neg && !has(s, "\\b(?:but|lekin|magar)\\b"))) {
            return outputV18(Mode.DISCARD, Collections.emptyList(),
                    "No request will be submitted. Any pending draft is cleared.", null);
        }

        // V18 explicit external topic & mixed-scope boundary.
        boolean external = has(s, "\\b(?:gaming|laptop|processor|football|worldcup|world cup|cricket|dollar|exchange rate|weather|president|bitcoin|stock market|movie|recipe)\\b");
        boolean domain = has(s, "\\b(?:booking|appointment|apointment|queue|token|workshop|service center|mechanic|vehicle|gari|car|bike)\\b");
        if (external && !domain) {
            outOfScope = true;
            return outputV18(Mode.REDIRECT, Collections.singletonList("OUT_OF_DOMAIN"),
                    "I can help with QueueNova services, vehicles, queues and appointments, not that external topic.", null);
        }
        if (external && has(s, "\\b(?:and|aur|also|bhi)\\b")) {
            return outputV18(Mode.CLARIFY, Arrays.asList("SERVICE_LIST", "BOOK_APPOINTMENT"),
                    "I can handle the QueueNova part. Which service request should we continue?", null);
        }
        if (domain) {
            outOfScope = false;
        } else if (outOfScope && has(s, "\\b(?:especially|particularly|which one|konsa best|best konsa)\\b")) {
            return outputV18(Mode.REDIRECT, Collections.singletonList("OUT_OF_DOMAIN"),
                    "That is outside QueueNova scope.", null);
        }

        // V18 recall of session-requested vehicle color or model year (not verified DB fields).
        boolean recall = has(s, "\\b(?:what|which|konsa|kaunsa|kon sa|kya)\\b")
                && has(s, "\\b(?:color|colour|rang|year|saal)\\b")
                && has(s, "\\b(?:said|say|told|tell|requested|bola|btaya|bataya|mention|mentioned|rakkhnay|rakhne)\\b");
        if (recall) {
            String key = has(s, "\\b(?:year|saal)\\b") ? "requested_model_year" : "requested_color";
            if (requested.containsKey(key)) {
                Object value = requested.get(key);
                Map<String, Object> ent = new LinkedHashMap<>();
                ent.put("previously_" + key, value);
                return outputV18(Mode.RECALL_REQUEST, Collections.singletonList("EDIT_VEHICLE"),
                        "You previously requested " + value + ". This is not a verified saved change.", ent);
            }
            return outputV18(Mode.CLARIFY, Collections.singletonList("EDIT_VEHICLE"),
                    "No such requested value in this session.", null);
        }

        // V18 vehicle edit entity capture (color / model year).
        boolean veh = has(s, "\\b(?:car|cars|vehicle|vehicles|gari|garian|gaari|corolla|civic|bike|motorcycle)\\b");
        boolean change = has(s, "\\b(?:update|change|edit|set|krdo|kardo|kar do|kr do|krna|karna|badal|make)\\b");
        List<String> colors = findAllGroup1(COLOR_TOKEN, s);
        Matcher yearMatcher = V18_YEAR.matcher(s);
        boolean hasYear = yearMatcher.find();
        if (change && (veh || "vehicle".equals(topic) || has(s, "\\b(?:vehicle|model year)\\b")) && (!colors.isEmpty() || hasYear)) {
            Map<String, Object> ent = new LinkedHashMap<>();
            Set<String> uniqueColors = new LinkedHashSet<>(colors);
            if (uniqueColors.size() > 1 && !has(s, "\\b" + colors.get(0) + "\\s+not\\s+" + colors.get(1) + "\\b")) {
                return outputV18(Mode.CLARIFY, Collections.singletonList("EDIT_VEHICLE"),
                        "Which single color should be requested?", null);
            }
            if (!colors.isEmpty()) {
                if (has(s, "\\bnot\\s+" + colors.get(0) + "\\b")) {
                    return outputV18(Mode.CLARIFY, Collections.singletonList("EDIT_VEHICLE"),
                            "Which color do you want instead?", null);
                }
                ent.put("requested_color", colors.get(0));
            }
            if (hasYear) {
                ent.put("requested_model_year", Integer.parseInt(yearMatcher.group(1)));
            }
            requested.putAll(ent);
            if (draft != null && draft.intents.equals(Collections.singletonList("EDIT_VEHICLE"))) {
                Map<String, Object> merged = new LinkedHashMap<>(draft.entities);
                merged.putAll(ent);
                ent = merged;
            }
            return draftV18("EDIT_VEHICLE", ent);
        }

        // V18 register vehicle how-to.
        if (veh && has(s, "\\b(?:register|registration|add|registered)\\b")
                && has(s, "\\b(?:how|kese|kaise|kesy|new|another|nayi|hoti|can i)\\b")
                && !has(s, "\\b(?:my registered|show|view|dikhao|kitni)\\b")) {
            return draftV18("REGISTER_VEHICLE", null);
        }

        // V18 explicit split read requests.
        if (has(s, "\\b(?:and|aur|also|bhi)\\b")) {
            List<String> splitIntents = new ArrayList<>();
            if (has(s, "\\b(?:rate|price|prices|cost|kharcha|charges)\\b")
                    && has(s, "\\b(?:service|tyre|tyres|repair|wash|alignment|oil)\\b")) {
                splitIntents.add("SERVICE_PRICE");
            }
            if (has(s, "\\b(?:booking|appointment|apointment)\\b")
                    && has(s, "\\b(?:status|confirmed|active)\\b")) {
                splitIntents.add("APPOINTMENT_STATUS");
            }
            if (has(s, "\\b(?:center|centre|workshop)\\b")
                    && has(s, "\\b(?:number|contact|phone|no|rabta)\\b")) {
                splitIntents.add("CENTER_CONTACT");
            }
            if (has(s, "\\b(?:center|centre|workshop|address)\\b")
                    && has(s, "\\b(?:location|address|pata|map)\\b")) {
                splitIntents.add("CENTER_ADDRESS");
            }
            if (splitIntents.size() > 1) {
                return readV18(splitIntents, extractCurrentEntities(s));
            }
        }

        // V18 entity extraction (services, day, time period).
        List<String> foundServices = extractServices(s, V18_SERVICES);
        if (!foundServices.isEmpty()) serviceCandidates = foundServices;
        Matcher dayMatcher = DAY_PATTERN.matcher(s);
        if (dayMatcher.find()) requestedDay = dayMatcher.group(1);
        Matcher periodMatcher = PERIOD_PATTERN.matcher(s);
        boolean periodInTurn = periodMatcher.find();
        if (periodInTurn) requestedPeriod = periodMatcher.group(1);

        Map<String, Object> turnEntities = buildSessionEntities();

        // V18 draft-only booking ("without confirming" / "confirm mat").
        if (has(s, "\\b(?:book|booking|appointment|apointment)\\b")
                && has(s, "\\b(?:confirm mat|confirm na|do not confirm|don t confirm|not confirm|not submit|without confirming)\\b")
                && !neg) {
            return draftV18("BOOK_APPOINTMENT", turnEntities);
        }

        // V18 contextual queue follow-ups.
        if (("queue".equals(topic) || (lastIntent != null && QUEUE_GROUP.contains(lastIntent)))
                && !has(s, "\\b(?:repair|service|fix|work|booking|appointment|slot)\\b")) {
            if (has(s, "\\b(?:kitni dair|kitna time|kitni der|how long|how much longer|how many minutes|how many mins|more minutes|more mins)\\b")) {
                return outputV18(Mode.CONTEXT_QUERY, Collections.singletonList("WAITING_TIME"),
                        "Check live queue estimate for the relevant token.", null);
            }
            if (has(s, "\\b(?:how many|kitne|kitnay)\\b") && has(s, "\\b(?:ahead|before|agay|aage|agaye|log)\\b")) {
                return outputV18(Mode.CONTEXT_QUERY, Collections.singletonList("QUEUE_POSITION"),
                        "Check live queue position.", null);
            }
        }

        // V18 contextual booking slot follow-ups.
        int wordCount = s.isEmpty() ? 0 : s.split(" ").length;
        if (("booking".equals(topic) || "SLOT_AVAILABILITY".equals(lastIntent))
                && periodInTurn
                && wordCount <= 9
                && !has(s, "\\b(?:cancel|book|reschedule|change|repair|open|close|price)\\b")) {
            return outputV18(Mode.CONTEXT_QUERY, Collections.singletonList("SLOT_AVAILABILITY"),
                    "Check actual slots matching the requested date and time period.", turnEntities);
        }

        // V18 explicit free/available slots read.
        if (has(s, "\\b(?:slot|slots)\\b")
                && has(s, "\\b(?:free|available|availab\\w*|khali|mil|open)\\b")
                && !has(s, "\\b(?:book|cancel|reschedule)\\b")) {
            return readV18(Collections.singletonList("SLOT_AVAILABILITY"), turnEntities);
        }

        // V18 fault/symptom clarification (no mechanical diagnosis).
        if ((!foundServices.isEmpty() || "service".equals(topic) || !serviceCandidates.isEmpty())
                && has(s, "\\b(?:not working|theek nai|theek nahi|kharab|bilkul ni|bilkul nhi|no cooling|cooling nahi|cooling nai|stopped working|broken|doesn t work)\\b")) {
            topic = "service";
            return outputV18(Mode.CLARIFY,
                    Arrays.asList("SERVICE_COMPATIBILITY", "SERVICE_LIST", "BOOK_APPOINTMENT"),
                    "Do you want to check service suitability, available services, or book a visit? I cannot diagnose the fault.",
                    turnEntities);
        }

        // Fall back to V16 + V14 + on-device classifier.
        Response r = respondV16(raw, s);
        if (r.mode == Mode.CLARIFY
                && (r.intents.contains("SERVICE_COMPATIBILITY") || r.intents.contains("SERVICE_LIST"))
                && !foundServices.isEmpty()) {
            topic = "service";
        }
        if (r.mode == Mode.READ_OR_EXPLAIN || r.mode == Mode.DRAFT_ACTION
                || r.mode == Mode.CONTEXT_QUERY || r.mode == Mode.MULTI_PLAN) {
            updateTopic(r.intents);
            if (intersects(r.intents, Arrays.asList("BOOK_APPOINTMENT", "SLOT_AVAILABILITY", "SERVICE_COMPATIBILITY",
                    "SERVICE_LIST", "SERVICE_PRICE", "SERVICE_DURATION", "WALK_IN"))) {
                Map<String, Object> merged = new LinkedHashMap<>(turnEntities);
                merged.putAll(r.entities);
                if (draft != null) draft = new Draft(draft.intents, merged);
                r = new Response(r.mode, r.intents, r.message, merged, r.confirmationRequired);
            }
            if (r.intents.contains("EDIT_VEHICLE") && r.mode == Mode.DRAFT_ACTION) {
                for (Map.Entry<String, Object> entry : r.entities.entrySet()) {
                    if (entry.getKey().startsWith("requested_")) {
                        requested.put(entry.getKey(), entry.getValue());
                    }
                }
            }
        }
        if (r.mode == Mode.REDIRECT) outOfScope = true;
        return r;
    }

    private Response respondV16(String raw, String s) {
        if (RESET_PHRASES.contains(s)) {
            reset();
            return new Response(Mode.RESET, Collections.emptyList(), "Conversation context cleared.", Collections.emptyMap(), false);
        }
        if (DISCARD_PHRASES.contains(s) && (draft != null || !options.isEmpty())) {
            draft = null;
            options = new ArrayList<>();
            return new Response(Mode.DISCARD, Collections.emptyList(),
                    "Pending request discarded. No changes made.", Collections.emptyMap(), false);
        }
        if (CONFIRM_PHRASES.contains(s)) {
            if (draft != null) {
                Draft d = draft;
                draft = null;
                return new Response(Mode.REVIEW_REQUIRED, d.intents,
                        "Review the verified record and required details in the app before submitting. Nothing has been changed.",
                        d.entities, hasWrite(d.intents));
            }
            return new Response(Mode.CLARIFY, Collections.emptyList(),
                    "What would you like to confirm? No action is pending.", Collections.emptyMap(), false);
        }
        if (!options.isEmpty()) {
            String choice = null;
            Matcher m = OPTION_NUM.matcher(s);
            if (m.matches()) {
                int idx = Integer.parseInt(m.group(1)) - 1;
                if (idx >= 0 && idx < options.size()) choice = options.get(idx);
            } else {
                for (String opt : options) {
                    if (normalize(label(opt)).equals(s)) {
                        choice = opt;
                        break;
                    }
                }
            }
            if (choice != null) {
                options = new ArrayList<>();
                lastIntent = choice;
                List<String> single = Collections.singletonList(choice);
                if (isWriteIntent(choice)) {
                    draft = new Draft(single, buildSessionEntities());
                    return new Response(Mode.DRAFT_ACTION, single,
                            "Select the relevant record and review required details before confirmation.",
                            draft.entities, true);
                }
                return new Response(Mode.READ_OR_EXPLAIN, single,
                        "Use the selected feature or retrieve authorized information in the app.",
                        buildSessionEntities(), false);
            }
        }

        // New substantive utterance clears pending options and draft.
        options = new ArrayList<>();
        draft = null;

        PlanResult plan = planV14(raw, s);
        Mode mode = plan.mode;
        List<String> intents = plan.intents;
        Map<String, Object> entities = plan.entities;

        if (plan.needsClassifier) {
            NovaClassifier.Decision d = classifier.classify(raw);
            if (d.accepted) {
                intents = Collections.singletonList(d.intent);
                mode = isWriteIntent(d.intent) ? Mode.DRAFT_ACTION : Mode.READ_OR_EXPLAIN;
            } else if (d.redirect) {
                mode = Mode.REDIRECT;
                intents = Collections.singletonList("OUT_OF_DOMAIN");
            } else {
                mode = Mode.CLARIFY;
                intents = new ArrayList<>(d.choices);
            }
        }

        if (mode == Mode.CLARIFY) {
            List<String> cleanOpts = new ArrayList<>();
            for (String item : intents) {
                if (!"OUT_OF_DOMAIN".equals(item) && !cleanOpts.contains(item) && cleanOpts.size() < 3) {
                    cleanOpts.add(item);
                }
            }
            options = cleanOpts;
            String msg = cleanOpts.isEmpty() ? "Please explain what you need." : "Which request do you mean?";
            return new Response(Mode.CLARIFY, cleanOpts, msg, entities, false);
        }

        if (intents.size() == 1 && (mode == Mode.READ_OR_EXPLAIN || mode == Mode.DRAFT_ACTION || mode == Mode.CONTEXT_QUERY)) {
            lastIntent = intents.get(0);
        }
        if ((mode == Mode.DRAFT_ACTION || mode == Mode.MULTI_PLAN) && hasWrite(intents)) {
            draft = new Draft(intents, entities);
        }

        return new Response(mode, intents, defaultMessage(mode, plan.note), entities,
                hasWrite(intents) && (mode == Mode.DRAFT_ACTION || mode == Mode.MULTI_PLAN || mode == Mode.REVIEW_REQUIRED));
    }

    private static final class PlanResult {
        final Mode mode;
        final List<String> intents;
        final Map<String, Object> entities;
        final String note;
        final boolean needsClassifier;

        PlanResult(Mode mode, List<String> intents, Map<String, Object> entities, String note, boolean needsClassifier) {
            this.mode = mode;
            this.intents = intents;
            this.entities = entities;
            this.note = note;
            this.needsClassifier = needsClassifier;
        }
    }

    private PlanResult planV14(String raw, String s) {
        Set<String> words = s.isEmpty() ? Collections.emptySet() : new HashSet<>(Arrays.asList(s.split(" ")));
        Map<String, Object> entities = new LinkedHashMap<>();

        List<String> found = extractServices(s, V14_SERVICES);
        if (!found.isEmpty()) entities.put("service_candidates", found);

        List<String> times = new ArrayList<>();
        String nfkcLower = Normalizer.normalize(raw, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        Matcher tm = V14_TIME.matcher(nfkcLower);
        while (tm.find()) {
            int hour = Integer.parseInt(tm.group(1));
            int minute = tm.group(2) == null ? 0 : Integer.parseInt(tm.group(2));
            String suffix = tm.group(3);
            boolean pm = "pm".equals(suffix) || "in the evening".equals(suffix) || "in evening".equals(suffix);
            times.add(String.format(Locale.ROOT, "%02d:%02d", (hour % 12) + (pm ? 12 : 0), minute));
        }
        if (!times.isEmpty()) entities.put("time_candidates", times);

        Matcher cm = V14_COUNTS.matcher(s);
        if (cm.find()) {
            int a = Integer.parseInt(cm.group(1));
            int b = cm.group(2) == null ? a : Integer.parseInt(cm.group(2));
            entities.put("history_count_range", Arrays.asList(a, b));
        }

        Matcher col = V14_COLOR.matcher(s);
        boolean hasColor = col.find();
        if (hasColor) {
            entities.put("requested_color", col.group(1));
        }

        Matcher yr = V14_YEAR.matcher(s);
        boolean hasYear = yr.find();
        if (hasYear) {
            entities.put("requested_model_year", Integer.parseInt(yr.group(1)));
        }

        if (has(s, "\\b(?:address|pata)\\b") && has(s, "\\b(?:contact|phone|number|rabta)\\b")) {
            return new PlanResult(Mode.MULTI_PLAN, Arrays.asList("CENTER_ADDRESS", "CENTER_CONTACT"),
                    entities, "Read both fields for selected authorized center; never invent values.", false);
        }
        if (has(s, "\\b(?:book|schedule)\\b") && has(s, "\\bappointments?\\b")) {
            if (words.contains("token") && (words.contains("turn") || words.contains("status"))) {
                return new PlanResult(Mode.MULTI_PLAN, Arrays.asList("BOOK_APPOINTMENT", "TOKEN_STATUS"),
                        entities, "Keep booking draft separate from authorized token lookup; ask missing date, vehicle and center.", false);
            }
            if (has(s, "\\b(?:availab\\w*|slots?)\\b") || !times.isEmpty()) {
                return new PlanResult(Mode.MULTI_PLAN, Arrays.asList("SLOT_AVAILABILITY", "BOOK_APPOINTMENT"),
                        entities, "Check actual availability; date and service selection required.", false);
            }
        }
        if (words.contains("token") && has(s, "\\b(?:expired|experid|expire)\\b") && has(s, "\\b(?:renew|again|new)\\b")) {
            return new PlanResult(Mode.MULTI_PLAN, Arrays.asList("TOKEN_STATUS", "JOIN_QUEUE"),
                    entities, "Verify status first; a new token may be required, not an automatic renewal.", false);
        }
        if (has(s, "\\b(?:what|konsa|kaunsa|which)\\b") && has(s, "\\b(?:color|colour|rang)\\b")
                && has(s, "\\b(?:said|requested|bola|rakkhnay|rakhne)\\b")) {
            Object prev = requested.get("requested_color");
            if (prev != null) {
                entities.put("previously_requested_color", prev);
                return new PlanResult(Mode.RECALL_REQUEST, Collections.singletonList("EDIT_VEHICLE"),
                        entities, "Recall requested value only; not evidence of a saved change.", false);
            }
            return new PlanResult(Mode.CLARIFY, Collections.singletonList("EDIT_VEHICLE"),
                    entities, "No previous requested color in current session.", false);
        }
        if (words.contains("vehicle") && has(s, "\\b(?:update|updated|changed)\\b") && has(s, "\\b(?:registration|profile)\\b")) {
            return new PlanResult(Mode.VERIFY_RECORD, Collections.singletonList("VIEW_VEHICLES"),
                    entities, "Check authorized backend record; cannot infer write success from chat.", false);
        }
        if (hasYear && ("EDIT_VEHICLE".equals(lastIntent) || words.contains("vehicle"))) {
            return new PlanResult(Mode.DRAFT_ACTION, Collections.singletonList("EDIT_VEHICLE"),
                    entities, "Model year candidate; choose vehicle, validate and confirm before editing.", false);
        }
        if (hasColor && words.contains("vehicle")) {
            return new PlanResult(Mode.DRAFT_ACTION, Collections.singletonList("EDIT_VEHICLE"),
                    entities, "Requested color only; choose vehicle and confirm before editing.", false);
        }
        if (has(s, "\\bdate\\b") && has(s, "\\b(?:change|edit|badal)\\b") && !has(s, "\\bappointment\\b")) {
            return new PlanResult(Mode.CLARIFY, Arrays.asList("EDIT_VEHICLE", "RESCHEDULE_APPOINTMENT"),
                    entities, "Which date? Official vehicle registration date may not be editable.", false);
        }
        if (has(s, "\\b(?:detail|datail|explain|understand|samjhao)\\b") && words.size() <= 5) {
            if (lastIntent != null && !"OUT_OF_DOMAIN".equals(lastIntent)) {
                return new PlanResult(Mode.EXPLAIN_PREVIOUS, Collections.singletonList(lastIntent),
                        entities, "Explain prior intent without replaying actions.", false);
            }
            return new PlanResult(Mode.CLARIFY, Collections.emptyList(), entities, "What would you like explained?", false);
        }
        if (has(s, "\\b(?:especially|particularly)\\b") && "OUT_OF_DOMAIN".equals(lastIntent)) {
            return new PlanResult(Mode.REDIRECT, Collections.singletonList("OUT_OF_DOMAIN"),
                    entities, "Continue scope boundary; no general automotive advice.", false);
        }
        if (has(s, "\\b(?:access|open)\\b") && words.size() <= 4 && lastIntent != null) {
            return new PlanResult(Mode.EXPLAIN_PREVIOUS, Collections.singletonList(lastIntent),
                    entities, "Guide user to previous feature, without replaying an action.", false);
        }
        if (has(s, "\\b(?:close|closing|opn|open)\\b") && words.contains("appointments")) {
            return new PlanResult(Mode.CLARIFY, Arrays.asList("OPENING_HOURS", "SLOT_AVAILABILITY"),
                    entities, "Distinguish business hours from appointment availability.", false);
        }
        if (has(s, "\\b(?:wasnt|missed|late)\\b") && has(s, "\\b(?:reach|rach|time|turn|appointment)\\b")) {
            return new PlanResult(Mode.CLARIFY, Arrays.asList("TOKEN_STATUS", "APPOINTMENT_STATUS"),
                    entities, "Ask which visit or token was missed.", false);
        }
        if (words.size() <= 5 && has(s, "\\b(?:turn|time)\\b") && !has(s, "\\b(?:wait|waiting|token)\\b")) {
            if ("WAITING_TIME".equals(lastIntent)) {
                return new PlanResult(Mode.CONTEXT_QUERY, Collections.singletonList("WAITING_TIME"),
                        entities, "Use explicit prior waiting-time context.", false);
            }
            return new PlanResult(Mode.CLARIFY, Arrays.asList("WAITING_TIME", "TOKEN_STATUS", "SERVICE_DURATION"),
                    entities, "Clarify whether waiting, turn status or repair duration.", false);
        }
        if ((!found.isEmpty() && words.size() <= 3) || (words.contains("damaged") && words.contains("car"))) {
            return new PlanResult(Mode.CLARIFY, Arrays.asList("SERVICE_LIST", "SERVICE_COMPATIBILITY", "BOOK_APPOINTMENT"),
                    entities, "Ask whether user needs service information, suitability or a booking.", false);
        }

        return new PlanResult(Mode.CLARIFY, Collections.emptyList(), entities, "", true);
    }

    private Response outputV18(Mode mode, List<String> intents, String message, Map<String, Object> entities) {
        List<String> dedup = new ArrayList<>(new LinkedHashSet<>(intents));
        Map<String, Object> ent = entities == null ? new LinkedHashMap<>() : new LinkedHashMap<>(entities);
        options = new ArrayList<>();
        if (mode == Mode.CLARIFY) {
            for (String item : dedup) {
                if (!"OUT_OF_DOMAIN".equals(item) && options.size() < 3) options.add(item);
            }
        }
        if ((mode == Mode.DRAFT_ACTION || mode == Mode.MULTI_PLAN) && hasWrite(dedup)) {
            draft = new Draft(dedup, ent);
        } else if (mode != Mode.RECALL_REQUEST) {
            draft = null;
        }
        if (mode != Mode.CLARIFY && mode != Mode.REDIRECT && mode != Mode.DISCARD
                && mode != Mode.RECALL_REQUEST && !dedup.isEmpty()) {
            lastIntent = dedup.get(dedup.size() - 1);
            updateTopic(dedup);
        }
        boolean needsConfirm = hasWrite(dedup)
                && (mode == Mode.DRAFT_ACTION || mode == Mode.MULTI_PLAN || mode == Mode.REVIEW_REQUIRED);
        return new Response(mode, dedup, message, ent, needsConfirm);
    }

    private Response readV18(List<String> intents, Map<String, Object> entities) {
        Mode mode = intents.size() > 1 ? Mode.MULTI_PLAN : Mode.READ_OR_EXPLAIN;
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < intents.size(); i++) {
            if (i > 0) names.append(", ");
            names.append(label(intents.get(i)));
        }
        return outputV18(mode, intents, "Checking authorized information for " + names + ".", entities);
    }

    private Response draftV18(String intent, Map<String, Object> entities) {
        return outputV18(Mode.DRAFT_ACTION, Collections.singletonList(intent),
                "Draft only. Select the correct record, verify details and review before submitting. Nothing has changed.",
                entities);
    }

    private Map<String, Object> buildSessionEntities() {
        Map<String, Object> ent = new LinkedHashMap<>();
        if (!serviceCandidates.isEmpty()) ent.put("service_candidates", new ArrayList<>(serviceCandidates));
        if (requestedDay != null) ent.put("requested_day_text", requestedDay);
        if (requestedPeriod != null) ent.put("requested_period", requestedPeriod);
        return ent;
    }

    private Map<String, Object> extractCurrentEntities(String s) {
        List<String> found = extractServices(s, V18_SERVICES);
        if (!found.isEmpty()) serviceCandidates = found;
        return buildSessionEntities();
    }

    private void updateTopic(List<String> intents) {
        if (intersects(intents, QUEUE_GROUP)) topic = "queue";
        else if (intersects(intents, VEHICLE_GROUP)) topic = "vehicle";
        else if (intersects(intents, BOOKING_GROUP)) topic = "booking";
        else if (intersects(intents, SERVICE_GROUP)) topic = "service";
    }

    private boolean matchesOptionLabel(String normalized) {
        for (String opt : options) {
            if (normalize(label(opt)).equals(normalized)) return true;
        }
        return false;
    }

    private static boolean has(String text, String regex) {
        return Pattern.compile(regex).matcher(text).find();
    }

    private static boolean hasWrite(Collection<String> intents) {
        for (String i : intents) if (isWriteIntent(i)) return true;
        return false;
    }

    private static boolean intersects(Collection<String> a, Collection<String> b) {
        for (String item : a) if (b.contains(item)) return true;
        return false;
    }

    private static List<String> extractServices(String s, Map<String, Pattern> patterns) {
        List<String> found = new ArrayList<>();
        for (Map.Entry<String, Pattern> entry : patterns.entrySet()) {
            if (entry.getValue().matcher(s).find()) found.add(entry.getKey());
        }
        return found;
    }

    private static List<String> findAllGroup1(Pattern p, String s) {
        List<String> out = new ArrayList<>();
        Matcher m = p.matcher(s);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    private static String defaultMessage(Mode mode, String fallback) {
        switch (mode) {
            case REDIRECT: return "I can help with QueueNova service centers, queues, vehicles and appointments.";
            case DRAFT_ACTION: return "Request prepared. Select the record and verify details before confirmation.";
            case MULTI_PLAN: return "We can handle each request separately. Any changes need review.";
            case READ_OR_EXPLAIN: return "Open the relevant feature or retrieve authorized information.";
            case EXPLAIN_PREVIOUS: return "I can explain the previous feature without repeating any action.";
            case CONTEXT_QUERY: return "Use the earlier request context for an authorized lookup.";
            case RECALL_REQUEST: return "This is the value you previously requested, not a verified saved record.";
            case VERIFY_RECORD: return "Check the actual authorized record in the app.";
            default: return fallback == null ? "" : fallback;
        }
    }
}
