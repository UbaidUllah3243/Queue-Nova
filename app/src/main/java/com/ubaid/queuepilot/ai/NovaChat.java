package com.ubaid.queuepilot.ai;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewParent;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.CustomerDashboardPolicy;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.*;

/**
 * Local V19 intent + dialogue assistant with read-only, account-scoped Firestore routes,
 * Copilot-style presentation, and complete QueueNova knowledge guidance.
 * Mutations always take place in existing user-confirmed forms, never in the model.
 */
public final class NovaChat {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Object SESSION_LOCK = new Object();

    private static final class TranscriptItem {
        final String speaker, value;
        TranscriptItem(String speaker, String value) { this.speaker = speaker; this.value = value; }
    }

    private static final class SessionState {
        final String uid, role;
        final List<TranscriptItem> history = new ArrayList<>();
        NovaDialogue dialogue;
        SessionState(String uid, String role) { this.uid = uid; this.role = role; }
    }

    private static SessionState activeSession;

    private final String uid, role, org, serviceId;
    private final Context context;
    private final BooleanSupplier pageValid;
    private final Consumer<String> navigate;
    private final LinearLayout messages;
    private final LinearLayout suggestions;
    private final View intro;
    private final View hero;
    private final EditText input;
    private final MaterialButton send;
    private final AtomicInteger generation = new AtomicInteger();
    private final AtomicInteger pendingReads = new AtomicInteger();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SessionState session;

    private NovaChat(Fragment owner, LinearLayout parent, String uid, String role, String org,
                     String serviceId, BooleanSupplier valid, Consumer<String> nav) {
        this.uid = uid;
        this.role = role;
        this.org = org;
        this.serviceId = serviceId;
        this.pageValid = valid;
        this.navigate = nav;
        this.context = owner.requireContext().getApplicationContext();
        this.session = obtainSession(uid, role);
        View root = owner.getLayoutInflater().inflate(R.layout.layout_nova_chat_preview, parent, false);
        parent.addView(root);
        messages = root.findViewById(R.id.novaChatMessages);
        suggestions = root.findViewById(R.id.novaChatSuggestions);
        intro = root.findViewById(R.id.novaChatIntro);
        hero = root.findViewById(R.id.novaChatHero);
        input = root.findViewById(R.id.novaChatInput);
        send = root.findViewById(R.id.novaChatSend);
        send.setOnClickListener(v -> submit());
        input.setOnEditorActionListener((v, actionId, event) -> {
            switch (actionId) {
                case EditorInfo.IME_ACTION_SEND:
                case EditorInfo.IME_ACTION_DONE:
                    submit();
                    return true;
                default:
                    return false;
            }
        });
        root.findViewById(R.id.novaChatClear).setOnClickListener(v -> resetConversation());
        EXEC.execute(() -> {
            try {
                ensureDialogue();
            } catch (Exception | LinkageError ignored) {
            }
        });
        List<TranscriptItem> restored;
        synchronized (SESSION_LOCK) {
            restored = new ArrayList<>(session.history);
        }
        if (restored.isEmpty()) {
            welcome();
        } else {
            boolean hasUser = false;
            for (TranscriptItem item : restored) {
                if ("You".equals(item.speaker)) hasUser = true;
                renderBubble(item.speaker, item.value);
            }
            if (hasUser) {
                setCompactHeader(true);
                suggestions.setVisibility(View.GONE);
            } else {
                setCompactHeader(false);
                renderStarterButtons();
            }
        }
    }

    private void setCompactHeader(boolean compact) {
        intro.setVisibility(compact ? View.GONE : View.VISIBLE);
        float d = hero.getResources().getDisplayMetrics().density;
        int padH = Math.round(14 * d);
        int padEnd = Math.round(10 * d);
        int padV = Math.round((compact ? 8 : 12) * d);
        hero.setPadding(padH, padV, padEnd, padV);
    }

    private static SessionState obtainSession(String uid, String role) {
        synchronized (SESSION_LOCK) {
            if (activeSession == null
                    || !Objects.equals(activeSession.uid, uid)
                    || !Objects.equals(activeSession.role, role)) {
                activeSession = new SessionState(uid, role);
            }
            return activeSession;
        }
    }

    /** Clears in-memory chat transcript and dialogue context (call on sign-out/account switch). */
    public static void clearSession() {
        synchronized (SESSION_LOCK) {
            if (activeSession != null && activeSession.dialogue != null) {
                activeSession.dialogue.reset();
            }
            activeSession = null;
        }
    }

    public static void show(Fragment owner, LinearLayout parent, String uid, String role, String org,
                            BooleanSupplier valid, Consumer<String> nav) {
        new NovaChat(owner, parent, uid, role, org, null, valid, nav);
    }

    public static void show(Fragment owner, LinearLayout parent, String uid, String role, String org,
                            String serviceId, BooleanSupplier valid, Consumer<String> nav) {
        new NovaChat(owner, parent, uid, role, org, serviceId, valid, nav);
    }

    private NovaDialogue ensureDialogue() throws Exception {
        synchronized (SESSION_LOCK) {
            if (session.dialogue != null) return session.dialogue;
        }
        NovaClassifier shared = NovaClassifier.getShared(context);
        synchronized (SESSION_LOCK) {
            if (session.dialogue == null) {
                session.dialogue = new NovaDialogue(shared::classify);
            }
            return session.dialogue;
        }
    }

    private void resetConversation() {
        generation.incrementAndGet();
        pendingReads.set(0);
        synchronized (SESSION_LOCK) {
            session.history.clear();
            if (session.dialogue != null) session.dialogue.reset();
        }
        messages.removeAllViews();
        suggestions.removeAllViews();
        suggestions.setVisibility(View.VISIBLE);
        setCompactHeader(false);
        send.setEnabled(true);
        welcome();
    }

    private boolean valid(int g) {
        return generation.get() == g
                && uid != null
                && Objects.equals(uid, FirebaseManager.getInstance().getCurrentUserId())
                && pageValid.getAsBoolean();
    }

    private void welcome() {
        setCompactHeader(false);
        reply(NovaKnowledge.welcomeMessage(role));
        renderStarterButtons();
    }

    private void renderStarterButtons() {
        suggestions.removeAllViews();
        suggestions.setVisibility(View.VISIBLE);
        if ("CUSTOMER".equals(role)) {
            quickButton("What is my token status?", "TOKEN_STATUS");
            quickButton("Show my upcoming appointments", "APPOINTMENT_STATUS");
            quickButton("Which services are available?", "SERVICE_LIST");
            quickButton("Show my registered vehicles", "VIEW_VEHICLES");
        } else if ("ADMIN".equals(role)) {
            quickButton("Show today's queues", "TOKEN_STATUS");
            quickButton("Show service bays overview", "BAY_AVAILABILITY");
            quickButton("Show organization services", "SERVICE_LIST");
            quickButton("What can you help me with?", "HELP");
        } else {
            quickButton("Show my assigned bays", "BAY_ASSIGNMENT");
            quickButton("Show today's queue status", "TOKEN_STATUS");
            quickButton("Show upcoming appointments", "APPOINTMENT_STATUS");
            quickButton("What can you help me with?", "HELP");
        }
    }

    private void quickButton(String label, String intent) {
        Context ctx = suggestions.getContext();
        float density = ctx.getResources().getDisplayMetrics().density;
        MaterialButton b = new MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setAllCaps(false);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setTextAppearance(R.style.TextAppearance_QueueNova_Caption);
        b.setCornerRadius(Math.round(12 * density));
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setMinHeight(Math.round(38 * density));
        b.setMinimumHeight(Math.round(38 * density));
        int padH = Math.round(12 * density);
        int padV = Math.round(6 * density);
        b.setPadding(padH, padV, padH, padV);
        b.setStrokeWidth(Math.round(1 * density));
        b.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.nova_outline_variant)));
        b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.nova_surface)));
        b.setTextColor(ContextCompat.getColor(ctx, R.color.nova_primary));
        b.setOnClickListener(v -> {
            if (!send.isEnabled()) return;
            int g = generation.incrementAndGet();
            pendingReads.set(0);
            bubble("You", label);
            resolveIntent(intent, Collections.emptyMap(), g);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Math.round(5 * density);
        suggestions.addView(b, lp);
    }

    private void bubble(String speaker, String value) {
        if ("You".equals(speaker)) {
            suggestions.setVisibility(View.GONE);
            setCompactHeader(true);
        }
        synchronized (SESSION_LOCK) {
            session.history.add(new TranscriptItem(speaker, value));
            if (session.history.size() > 60) {
                session.history.subList(0, session.history.size() - 60).clear();
            }
        }
        renderBubble(speaker, value);
    }

    private void renderBubble(String speaker, String value) {
        Context ctx = messages.getContext();
        float density = ctx.getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * density);
        int inset = Math.round(24 * density);
        boolean user = "You".equals(speaker);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad, pad, pad);
        container.setBackgroundResource(R.drawable.bg_nova_setting);

        int textColor;
        if (user) {
            container.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.nova_primary_container)));
            textColor = ContextCompat.getColor(ctx, R.color.nova_on_primary_container);
        } else {
            textColor = ContextCompat.getColor(ctx, R.color.nova_on_surface);
        }

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        if (!user) {
            ImageView avatar = new ImageView(ctx);
            int iconSize = Math.round(20 * density);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
            iconLp.setMarginEnd(Math.round(7 * density));
            avatar.setImageResource(R.drawable.ic_v2_ai_signature);
            avatar.setScaleType(ImageView.ScaleType.FIT_CENTER);
            avatar.setContentDescription(ctx.getString(R.string.nova_ai_badge_desc));
            header.addView(avatar, iconLp);
        }

        TextView speakerView = new TextView(ctx);
        speakerView.setText(user ? "You" : "Nova AI");
        speakerView.setTextAppearance(R.style.TextAppearance_QueueNova_Caption);
        speakerView.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(ctx, R.font.plus_jakarta_bold));
        speakerView.setTextColor(user
                ? textColor
                : ContextCompat.getColor(ctx, R.color.nova_primary));
        header.addView(speakerView);
        container.addView(header);

        TextView bodyView = new TextView(ctx);
        bodyView.setText(value);
        bodyView.setTextAppearance(R.style.TextAppearance_QueueNova_Body);
        bodyView.setLineSpacing(Math.round(2 * density), 1f);
        bodyView.setTextColor(textColor);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(-1, -2);
        bodyLp.topMargin = Math.round(5 * density);
        container.addView(bodyView, bodyLp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Math.round(8 * density);
        if (user) lp.setMarginStart(inset);
        else lp.setMarginEnd(inset);
        messages.addView(container, lp);
        if (messages.getChildCount() > 75) {
            messages.removeViews(0, messages.getChildCount() - 75);
        }
        scrollToBottom();
    }

    private void reply(String s) {
        bubble("Nova", s);
    }

    private void button(String title, Runnable action) {
        Context ctx = messages.getContext();
        float density = ctx.getResources().getDisplayMetrics().density;
        MaterialButton b = new MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(title);
        b.setAllCaps(false);
        b.setCornerRadius(Math.round(14 * density));
        b.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.nova_outline_variant)));
        b.setTextColor(ContextCompat.getColor(ctx, R.color.nova_primary));
        b.setOnClickListener(v -> {
            if (valid(generation.get()) && send.isEnabled()) action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Math.round(6 * density);
        messages.addView(b, lp);
        scrollToBottom();
    }

    private void scrollToBottom() {
        messages.post(() -> {
            for (ViewParent parent = messages.getParent(); parent != null; parent = parent.getParent()) {
                if (parent instanceof NestedScrollView) {
                    ((NestedScrollView) parent).fullScroll(View.FOCUS_DOWN);
                    return;
                }
            }
        });
    }

    private void submit() {
        if (!send.isEnabled() || !valid(generation.get())) return;
        CharSequence raw = input.getText();
        String text = raw == null ? "" : raw.toString().trim();
        if (text.isEmpty()) return;
        int g = generation.incrementAndGet();
        pendingReads.set(0);
        input.setText("");
        bubble("You", text);
        submitText(text, g);
    }

    private void submitText(String text, int g) {
        send.setEnabled(false);
        EXEC.execute(() -> {
            try {
                NovaDialogue.Response response = ensureDialogue().respond(text);
                main.post(() -> {
                    if (!valid(g)) return;
                    send.setEnabled(true);
                    handleResponse(text, response, g);
                });
            } catch (Exception | LinkageError e) {
                android.util.Log.e("NovaAI", "Model inference failed", e);
                main.post(() -> {
                    if (valid(g)) {
                        send.setEnabled(true);
                        NovaKnowledge.TopicAnswer fallback = NovaKnowledge.answerTopicQuestion(text, role);
                        if (fallback != null) {
                            reply(fallback.message);
                            if (fallback.destination != null) {
                                button("Open " + NovaKnowledge.destinationLabel(fallback.destination),
                                        () -> navigate.accept(fallback.destination));
                            }
                        } else {
                            reply("Nova AI couldn't answer that right now. " + NovaKnowledge.helpMessage(role));
                        }
                    }
                });
            }
        });
    }

    private void handleResponse(String rawText, NovaDialogue.Response r, int g) {
        if (!valid(g)) return;
        switch (r.mode) {
            case RESET:
                resetConversation();
                return;
            case REDIRECT:
            case DISCARD:
            case RECALL_REQUEST:
                reply(r.message);
                return;
            case CLARIFY: {
                NovaKnowledge.TopicAnswer faq = NovaKnowledge.answerTopicQuestion(rawText, role);
                if (faq != null) {
                    reply(faq.message);
                    if (faq.destination != null) {
                        button("Open " + NovaKnowledge.destinationLabel(faq.destination),
                                () -> navigate.accept(faq.destination));
                    }
                    return;
                }
                reply(r.message.isEmpty() ? "I'm not certain what you mean. Choose a topic or ask again." : r.message);
                int idx = 0;
                for (String option : r.intents) {
                    final int num = ++idx;
                    button(num + ". " + NovaKnowledge.friendlyIntent(option), () -> {
                        if (!valid(g)) return;
                        int nextG = generation.incrementAndGet();
                        pendingReads.set(0);
                        bubble("You", NovaKnowledge.friendlyIntent(option));
                        submitText("option " + num, nextG);
                    });
                }
                return;
            }
            case EXPLAIN_PREVIOUS:
                if (!r.intents.isEmpty()) {
                    String prev = r.intents.get(0);
                    reply(NovaKnowledge.friendlyIntent(prev) + ":\n" + NovaKnowledge.explainIntent(prev, role));
                    String dest = NovaKnowledge.destinationFor(prev, role);
                    if (dest != null) {
                        button("Open " + NovaKnowledge.destinationLabel(dest), () -> navigate.accept(dest));
                    }
                } else {
                    reply(r.message.isEmpty() ? NovaKnowledge.helpMessage(role) : r.message);
                }
                return;
            case REVIEW_REQUIRED: {
                String summary = formatEntities(r.entities);
                reply(r.message + (summary.isEmpty() ? "" : "\n" + summary));
                for (String intent : r.intents) {
                    String dest = NovaKnowledge.destinationFor(intent, role);
                    if (dest != null) {
                        button("Open " + NovaKnowledge.destinationLabel(dest), () -> navigate.accept(dest));
                    }
                }
                return;
            }
            case DRAFT_ACTION: {
                String draftSummary = formatEntities(r.entities);
                String note = draftSummary.isEmpty() ? "" : "\nDetails noted: " + draftSummary;
                if (!r.intents.isEmpty()) {
                    resolveWriteDraft(r.intents.get(0), note, g);
                } else {
                    reply(r.message + note);
                }
                return;
            }
            case MULTI_PLAN:
                reply(r.message);
                for (String intent : r.intents) {
                    if (NovaDialogue.isWriteIntent(intent)) {
                        String ent = formatEntities(r.entities);
                        resolveWriteDraft(intent, ent.isEmpty() ? "" : "\nCaptured details (not saved): " + ent, g);
                    } else {
                        resolveIntent(intent, r.entities, g);
                    }
                }
                return;
            case READ_OR_EXPLAIN:
            case CONTEXT_QUERY:
            case VERIFY_RECORD:
            default:
                if (r.intents.isEmpty()) {
                    NovaKnowledge.TopicAnswer faq = NovaKnowledge.answerTopicQuestion(rawText, role);
                    if (faq != null) {
                        reply(faq.message);
                        if (faq.destination != null) {
                            button("Open " + NovaKnowledge.destinationLabel(faq.destination),
                                    () -> navigate.accept(faq.destination));
                        }
                    } else {
                        reply(r.message.isEmpty() ? NovaKnowledge.helpMessage(role) : r.message);
                    }
                } else {
                    for (String intent : r.intents) {
                        resolveIntent(intent, r.entities, g);
                    }
                }
        }
    }

    private <T> void read(Task<RepositoryResult<T>> task, int g, String intent,
                          Map<String, Object> entities, Function<T, String> format, String actionDestination) {
        pendingReads.incrementAndGet();
        send.setEnabled(false);
        task.addOnCompleteListener(done -> {
            if (!valid(g)) return;
            if (pendingReads.decrementAndGet() <= 0) {
                pendingReads.set(0);
                send.setEnabled(true);
            }
            RepositoryResult<T> result = done.isSuccessful() ? done.getResult() : null;
            if (result == null || !result.isSuccess()) {
                reply(NovaKnowledge.offlineGuide(intent, role, entities));
                String dest = actionDestination != null ? actionDestination : NovaKnowledge.destinationFor(intent, role);
                if (dest != null) {
                    button("Open " + NovaKnowledge.destinationLabel(dest), () -> navigate.accept(dest));
                }
                return;
            }
            try {
                reply(format.apply(result.getData()));
                if (actionDestination != null) {
                    button("Open " + NovaKnowledge.destinationLabel(actionDestination), () -> navigate.accept(actionDestination));
                }
            } catch (RuntimeException e) {
                reply(NovaKnowledge.offlineGuide(intent, role, entities));
            }
        });
    }

    private void link(String message, String destination) {
        reply(message);
        if (destination != null) {
            button("Open " + NovaKnowledge.destinationLabel(destination), () -> navigate.accept(destination));
        }
    }

    private static String safe(String value) {
        return value == null || value.isEmpty() ? "Not specified" : value;
    }

    private static String stamp(com.google.firebase.Timestamp value) {
        return value == null ? "Time not recorded" : DateFormat.getDateTimeInstance().format(value.toDate());
    }

    private static String bounded(int size) {
        return size >= 50 ? "\nShowing up to 50 records." : "";
    }

    private static String tokens(List<TokenModel> list, String uid, int maxCount) {
        StringBuilder b = new StringBuilder();
        int shown = 0;
        for (TokenModel t : list) {
            if (Objects.equals(uid, t.getUserId())) {
                if (maxCount > 0 && shown >= maxCount) break;
                b.append(safe(t.getTokenNumber())).append(" • ").append(safe(t.getStatus()))
                        .append(" • ").append(safe(t.getVehicleLabel())).append("\n")
                        .append(stamp(t.getCreatedAt())).append("\n");
                shown++;
            }
        }
        return b.length() == 0 ? "No matching tokens found." : b.toString().trim() + bounded(list.size());
    }

    private void resolveWriteDraft(String intent, String entityNote, int g) {
        if (!valid(g)) return;
        String guide = NovaKnowledge.explainIntent(intent, role);
        String dest = NovaKnowledge.destinationFor(intent, role);
        link(guide + "\nReview and confirm this action in the app when you're ready." + entityNote, dest);
    }

    private void resolveIntent(String intent, Map<String, Object> entities, int g) {
        if (!valid(g)) return;
        boolean customer = "CUSTOMER".equals(role);
        List<String> requestedServices = extractServiceCandidates(entities);
        switch (intent) {
            case "GREETING":
                reply(NovaKnowledge.welcomeMessage(role));
                return;
            case "THANKS":
                reply("You're welcome! Ask anytime if you need help with QueueNova.");
                return;
            case "GOODBYE":
                reply("Take care! I'm here whenever you need help with your QueueNova workspace.");
                return;
            case "HELP":
                reply(NovaKnowledge.helpMessage(role));
                return;
            case "OUT_OF_DOMAIN":
                reply(NovaKnowledge.explainIntent("OUT_OF_DOMAIN", role));
                return;
            case "SERVICE_LIST":
            case "SERVICE_PRICE":
            case "SERVICE_DURATION":
            case "SERVICE_COMPATIBILITY":
            case "WALK_IN":
                read(org == null
                                ? new ServiceRepository().listAllActiveServices()
                                : new ServiceRepository().listActiveServices(org),
                        g, intent, entities,
                        list -> formatServices(list, intent, requestedServices),
                        NovaKnowledge.destinationFor(intent, role));
                return;
            case "CENTER_LIST":
            case "CENTER_ADDRESS":
            case "CENTER_CONTACT":
            case "SUPPORT":
                read(new OrganizationRepository().listActiveAutomotiveOrganizations(),
                        g, intent, entities,
                        list -> formatOrganizations(list, intent),
                        NovaKnowledge.destinationFor(intent, role));
                return;
            case "OPENING_HOURS":
                link(NovaKnowledge.explainIntent("OPENING_HOURS", role),
                        NovaKnowledge.destinationFor("OPENING_HOURS", role));
                return;
            case "ACCOUNT_PROFILE":
                read(new UserRepository().getMyProfile(), g, intent, entities, u -> {
                    if (u == null || !Objects.equals(uid, u.getUid())) {
                        return NovaKnowledge.explainIntent("ACCOUNT_PROFILE", role);
                    }
                    return "Your QueueNova profile:\n"
                            + "Name: " + safe(u.getFullName()) + "\n"
                            + "Email: " + safe(u.getEmail()) + "\n"
                            + "Phone: " + safe(u.getPhoneNumber()) + "\n"
                            + "Role: " + safe(u.getRole()) + " • " + safe(u.getAccountStatus());
                }, "ACCOUNT");
                return;
            case "PASSWORD_RESET":
            case "REMINDER_SETTINGS":
                link(NovaKnowledge.explainIntent(intent, role), NovaKnowledge.destinationFor(intent, role));
                return;
            case "NOTIFICATIONS":
                read(new NotificationRepository().listMyNotifications(), g, intent, entities,
                        this::formatNotifications, "NOTIFICATIONS");
                return;
            case "BAY_ASSIGNMENT":
            case "BAY_AVAILABILITY":
                resolveBays(intent, entities, g);
                return;
            default:
                break;
        }
        if (!customer) {
            resolveOperatorIntent(intent, entities, g);
            return;
        }
        switch (intent) {
            case "TOKEN_STATUS":
            case "SERVICE_STATUS":
            case "TOKEN_HISTORY": {
                boolean history = "TOKEN_HISTORY".equals(intent);
                int limit = history ? extractMaxCount(entities) : 0;
                read(history ? new TokenRepository().listMyTokens() : new TokenRepository().listMyActiveTokens(),
                        g, intent, entities,
                        list -> tokens(list, uid, limit)
                                + ("SERVICE_STATUS".equals(intent)
                                ? "\nStages: Waiting -> Called -> Serving -> Completed."
                                : ""),
                        "BOOKINGS");
                return;
            }
            case "QUEUE_POSITION":
            case "WAITING_TIME":
                resolveCustomerQueueProgress(intent, entities, g);
                return;
            case "APPOINTMENT_STATUS":
            case "APPOINTMENT_HISTORY":
                read("APPOINTMENT_HISTORY".equals(intent)
                                ? new AppointmentRepository().listMyAppointments()
                                : new AppointmentRepository().listMyUpcomingAppointments(),
                        g, intent, entities,
                        this::formatCustomerAppointments,
                        "BOOKINGS");
                return;
            case "VIEW_VEHICLES":
                read(new VehicleRepository().listMyVehicles(), g, intent, entities,
                        this::formatVehicles, "VEHICLES");
                return;
            case "SLOT_AVAILABILITY":
                read(org == null
                                ? new ServiceRepository().listAllActiveServices()
                                : new ServiceRepository().listActiveServices(org),
                        g, intent, entities,
                        list -> formatBookableSlotServices(list, requestedServices, entities),
                        "SERVICES");
                return;
            case "QR_PASS":
                read(new TokenRepository().listMyActiveTokens(), g, intent, entities, list -> {
                    StringBuilder sb = new StringBuilder();
                    int active = 0;
                    for (TokenModel t : list) {
                        if (Objects.equals(uid, t.getUserId()) && CustomerDashboardPolicy.activeToken(t.getStatus())) {
                            sb.append("• Token ").append(safe(t.getTokenNumber()))
                                    .append(" (").append(safe(t.getStatus())).append(")\n");
                            active++;
                        }
                    }
                    if (active > 0) {
                        return "Active QR pass ready in Bookings:\n" + sb.toString().trim()
                                + "\n\nOpen Bookings and tap QR pass / Show QR to display it for staff scanning.";
                    }
                    return "No active queue token QR pass right now. " + NovaKnowledge.explainIntent("QR_PASS", role);
                }, "BOOKINGS");
                return;
            case "SERVICE_HISTORY":
                read(new VehicleRepository().listMyVehicles(), g, intent, entities, list -> {
                    StringBuilder sb = new StringBuilder();
                    int count = 0;
                    for (VehicleModel v : list) {
                        if (Objects.equals(uid, v.getUserId())) {
                            sb.append("• ").append(safe(v.getManufacturer())).append(" ").append(safe(v.getModel()))
                                    .append(" (").append(safe(v.getRegistrationNumber())).append(")\n");
                            count++;
                        }
                    }
                    if (count == 0) {
                        return "You don't have any registered vehicles yet. " + NovaKnowledge.explainIntent("SERVICE_HISTORY", role);
                    }
                    return "Open Service History and pick one of your vehicles to view completed jobs & submit ratings:\n"
                            + sb.toString().trim();
                }, "HISTORY");
                return;
            case "JOIN_QUEUE":
            case "BOOK_APPOINTMENT":
            case "CANCEL_TOKEN":
            case "CANCEL_APPOINTMENT":
            case "RESCHEDULE_APPOINTMENT":
            case "REGISTER_VEHICLE":
            case "EDIT_VEHICLE":
            case "REMOVE_VEHICLE":
                resolveWriteDraft(intent, "", g);
                return;
            default:
                reply(NovaKnowledge.explainIntent(intent, role));
        }
    }

    private void resolveCustomerQueueProgress(String intent, Map<String, Object> entities, int g) {
        pendingReads.incrementAndGet();
        send.setEnabled(false);
        new TokenRepository().listMyActiveTokens().addOnCompleteListener(done -> {
            if (!valid(g)) return;
            RepositoryResult<List<TokenModel>> result = done.isSuccessful() ? done.getResult() : null;
            if (result == null || !result.isSuccess() || result.getData() == null) {
                finishReadAndReply(g, NovaKnowledge.offlineGuide(intent, role, entities), "BOOKINGS");
                return;
            }
            TokenModel active = null;
            for (TokenModel t : result.getData()) {
                if (Objects.equals(uid, t.getUserId()) && CustomerDashboardPolicy.activeToken(t.getStatus())) {
                    active = t;
                    break;
                }
            }
            if (active == null) {
                finishReadAndReply(g,
                        "You have no active queue token right now.\n" + NovaKnowledge.explainIntent(intent, role),
                        "SERVICES");
                return;
            }
            final TokenModel token = active;
            String base = "Token " + safe(token.getTokenNumber()) + " • " + safe(token.getStatus())
                    + " • " + safe(token.getVehicleLabel());
            if ("WAITING".equals(token.getStatus()) && token.getQueueId() != null) {
                new QueueRepository().getQueue(token.getQueueId()).addOnCompleteListener(qDone -> {
                    if (!valid(g)) return;
                    RepositoryResult<QueueModel> qRes = qDone.isSuccessful() ? qDone.getResult() : null;
                    QueueModel q = qRes != null && qRes.isSuccess() ? qRes.getData() : null;
                    String progressNote;
                    if (q != null && Objects.equals(token.getQueueId(), q.getQueueId())) {
                        long bound = QueueCustomerPolicy.earlierBound(token.getSequenceNumber(), q.getWaitingCount());
                        if (bound == 0) {
                            progressNote = "\nYou're next in queue! Watch for your turn call.";
                        } else if (bound > 0) {
                            progressNote = "\nUp to " + bound + " earlier vehicle" + (bound == 1 ? "" : "s")
                                    + " waiting. Exact wait time is not guaranteed and updates as bays progress.";
                        } else {
                            progressNote = "\nOpen Bookings to track live queue progress. Exact wait time is not guaranteed.";
                        }
                    } else {
                        progressNote = "\nOpen Bookings to track live queue progress. Exact wait time is not guaranteed.";
                    }
                    finishReadAndReply(g, base + progressNote, "BOOKINGS");
                });
            } else {
                String stage = "CALLED".equals(token.getStatus())
                        ? "\nYour turn has been called — please proceed to reception or your assigned bay."
                        : "\nYour vehicle is currently being served.";
                finishReadAndReply(g, base + stage, "BOOKINGS");
            }
        });
    }

    private void finishReadAndReply(int g, String message, String destination) {
        if (!valid(g)) return;
        if (pendingReads.decrementAndGet() <= 0) {
            pendingReads.set(0);
            send.setEnabled(true);
        }
        link(message, destination);
    }

    private void resolveOperatorIntent(String intent, Map<String, Object> entities, int g) {
        boolean admin = "ADMIN".equals(role);
        String today = QueueCustomerPolicy.today(System.currentTimeMillis());
        switch (intent) {
            case "TOKEN_STATUS":
            case "SERVICE_STATUS":
            case "QUEUE_POSITION":
            case "WAITING_TIME":
            case "TOKEN_HISTORY":
                if (admin && org != null && !org.isEmpty()) {
                    read(new AdminDashboardRepository().listDailyQueues(org, today), g, intent, entities,
                            list -> formatOperatorQueues(list, today), "QUEUES");
                    return;
                }
                if (org != null && !org.isEmpty() && serviceId != null && !serviceId.isEmpty()) {
                    read(new QueueRepository().listServiceQueues(org, serviceId, today), g, intent, entities,
                            list -> formatOperatorQueues(list, today), "QUEUES");
                    return;
                }
                link(NovaKnowledge.explainIntent(intent, role)
                        + "\nSelect an assigned service from Home first to inspect its live queues here.", "QUEUES");
                return;
            case "APPOINTMENT_STATUS":
            case "APPOINTMENT_HISTORY":
            case "SLOT_AVAILABILITY":
                if (admin && org != null && !org.isEmpty()) {
                    read(new AdminDashboardRepository().listAppointments(org), g, intent, entities,
                            this::formatOperatorAppointments, "VISITS");
                    return;
                }
                if (org != null && !org.isEmpty() && serviceId != null && !serviceId.isEmpty()) {
                    read(new AppointmentRepository().listServiceAppointmentsForStaff(org, serviceId), g, intent, entities,
                            this::formatOperatorAppointments, "VISITS");
                    return;
                }
                link(NovaKnowledge.explainIntent(intent, role), "VISITS");
                return;
            case "SERVICE_HISTORY":
                if (admin && org != null && !org.isEmpty()) {
                    read(new AdminDashboardRepository().listServiceRecords(org), g, intent, entities,
                            this::formatServiceRecords, "RECORDS");
                    return;
                }
                link(NovaKnowledge.explainIntent(intent, role), "QUEUES");
                return;
            case "QR_PASS":
            case "JOIN_QUEUE":
            case "CANCEL_TOKEN":
            case "BOOK_APPOINTMENT":
            case "CANCEL_APPOINTMENT":
            case "RESCHEDULE_APPOINTMENT":
            case "VIEW_VEHICLES":
            case "REGISTER_VEHICLE":
            case "EDIT_VEHICLE":
            case "REMOVE_VEHICLE":
                link(NovaKnowledge.explainIntent(intent, role), NovaKnowledge.destinationFor(intent, role));
                return;
            default:
                link(NovaKnowledge.explainIntent(intent, role), NovaKnowledge.destinationFor(intent, role));
        }
    }

    private void resolveBays(String intent, Map<String, Object> entities, int g) {
        if ("CUSTOMER".equals(role)) {
            read(new TokenRepository().listMyActiveTokens(), g, intent, entities, list -> {
                for (TokenModel t : list) {
                    if (Objects.equals(uid, t.getUserId()) && CustomerDashboardPolicy.activeToken(t.getStatus())) {
                        if (t.getCounterId() != null && !t.getCounterId().isEmpty()) {
                            return "Token " + safe(t.getTokenNumber()) + " has an assigned service bay. "
                                    + "Check with reception or open Bookings for live status.";
                        }
                        return "Token " + safe(t.getTokenNumber()) + " (" + safe(t.getStatus())
                                + ") does not have a bay assigned yet. Staff assign a bay when calling your turn.";
                    }
                }
                return NovaKnowledge.explainIntent(intent, role);
            }, "BOOKINGS");
            return;
        }
        if ("ADMIN".equals(role) && org != null && !org.isEmpty()) {
            read(new AdminDashboardRepository().listBays(org), g, intent, entities,
                    list -> formatBays(list, intent, false), "BAYS");
            return;
        }
        if ("STAFF".equals(role) && org != null && !org.isEmpty() && serviceId != null && !serviceId.isEmpty()) {
            read(new CounterRepository().listServiceCounters(org, serviceId), g, intent, entities,
                    list -> formatBays(list, intent, true), "BAYS");
            return;
        }
        link("Select an assigned service from Home to inspect service bays, or open Service Bays directly.", "BAYS");
    }

    private String formatOrganizations(List<OrganizationModel> list, String intent) {
        StringBuilder b = new StringBuilder();
        for (OrganizationModel o : list) {
            if ("CENTER_ADDRESS".equals(intent)) {
                b.append(safe(o.getName())).append(" • ").append(safe(o.getAddress())).append("\n");
            } else if ("CENTER_CONTACT".equals(intent) || "SUPPORT".equals(intent)) {
                b.append(safe(o.getName())).append(" • ").append(safe(o.getContactNumber())).append("\n");
            } else {
                b.append(safe(o.getName())).append("\n")
                        .append(safe(o.getAddress())).append(" • ").append(safe(o.getContactNumber())).append("\n");
            }
        }
        return b.length() == 0 ? "No active centers found." : b.toString().trim() + bounded(list.size());
    }

    private String formatNotifications(List<NotificationModel> list) {
        int unread = 0;
        StringBuilder preview = new StringBuilder();
        int shown = 0;
        for (NotificationModel n : list) {
            if (!Objects.equals(uid, n.getUserId())) continue;
            if (!Boolean.TRUE.equals(n.getIsRead())) unread++;
            if (shown < 3) {
                preview.append("• ").append(safe(n.getTitle()));
                if (n.getMessage() != null && !n.getMessage().isEmpty()) {
                    preview.append(": ").append(n.getMessage());
                }
                preview.append("\n");
                shown++;
            }
        }
        if (shown == 0) return "Your inbox is clear — no notifications right now.";
        return "Notifications (" + unread + " unread):\n" + preview.toString().trim() + bounded(list.size());
    }

    private String formatCustomerAppointments(List<AppointmentModel> list) {
        StringBuilder b = new StringBuilder();
        for (AppointmentModel a : list) {
            if (Objects.equals(uid, a.getUserId())) {
                b.append(safe(a.getVehicleLabel())).append(" • ").append(safe(a.getStatus()))
                        .append("\n").append(stamp(a.getStartTime())).append("\n");
            }
        }
        return b.length() == 0 ? "No matching appointments found." : b.toString().trim() + bounded(list.size());
    }

    private String formatVehicles(List<VehicleModel> list) {
        StringBuilder b = new StringBuilder();
        for (VehicleModel v : list) {
            if (Objects.equals(uid, v.getUserId())) {
                b.append(safe(v.getManufacturer())).append(" ").append(safe(v.getModel()))
                        .append(" • ").append(safe(v.getRegistrationNumber()))
                        .append(Boolean.TRUE.equals(v.getIsActive()) ? "" : " (Archived)")
                        .append("\n");
            }
        }
        return b.length() == 0 ? "No registered vehicles found. Open My Garage to add your first vehicle."
                : b.toString().trim() + bounded(list.size());
    }

    private String formatBookableSlotServices(List<ServiceModel> list, List<String> candidates, Map<String, Object> entities) {
        List<ServiceModel> bookable = new ArrayList<>();
        for (ServiceModel s : list) {
            if (org != null && !org.isEmpty() && !Objects.equals(org, s.getOrganizationId())) continue;
            if (Boolean.TRUE.equals(s.getSupportsAppointments())
                    && s.getEstimatedDurationMinutes() != null && s.getEstimatedDurationMinutes() <= 60) {
                bookable.add(s);
            }
        }
        List<ServiceModel> matched = new ArrayList<>();
        if (!candidates.isEmpty()) {
            for (ServiceModel s : bookable) {
                if (matchesAnyCandidate(s, candidates)) matched.add(s);
            }
        }
        List<ServiceModel> shown = !matched.isEmpty() ? matched : bookable;
        String ent = formatEntities(entities);
        StringBuilder sb = new StringBuilder();
        sb.append("Live 1-hour appointment slots are checked in Services -> Book visit.");
        if (!ent.isEmpty()) sb.append("\nNoted preference: ").append(ent);
        if (!shown.isEmpty()) {
            sb.append("\nAppointment-enabled services (<= 60 min):\n");
            int count = 0;
            for (ServiceModel s : shown) {
                if (count++ >= 8) break;
                sb.append("• ").append(safe(s.getName())).append(" (")
                        .append(durationLabel(s)).append(" • ").append(priceLabel(s)).append(")\n");
            }
        }
        return sb.toString().trim();
    }

    private String formatOperatorQueues(List<QueueModel> list, String day) {
        StringBuilder b = new StringBuilder();
        int count = 0;
        for (QueueModel q : list) {
            if (org != null && !org.isEmpty() && !Objects.equals(org, q.getOrganizationId())) continue;
            long waiting = q.getWaitingCount() == null ? 0L : q.getWaitingCount();
            long issued = q.getLastIssuedNumber() == null ? 0L : q.getLastIssuedNumber();
            long completed = q.getCompletedCount() == null ? 0L : q.getCompletedCount();
            b.append("• ").append(safe(q.getStatus()))
                    .append(" • Waiting: ").append(waiting)
                    .append(" • Issued: ").append(issued)
                    .append(" • Done: ").append(completed)
                    .append("\n");
            count++;
        }
        if (count == 0) return "No queues opened for " + day + " yet. Open Queues to start today's queue.";
        return "Queues for " + day + " (" + count + "):\n" + b.toString().trim() + bounded(list.size());
    }

    private String formatOperatorAppointments(List<AppointmentModel> list) {
        StringBuilder b = new StringBuilder();
        int shown = 0;
        for (AppointmentModel a : list) {
            if (org != null && !org.isEmpty() && !Objects.equals(org, a.getOrganizationId())) continue;
            if (!"CONFIRMED".equals(a.getStatus()) && !"CHECKED_IN".equals(a.getStatus())) continue;
            if (shown++ < 8) {
                b.append("• ").append(safe(a.getStatus())).append(" • ")
                        .append(safe(a.getVehicleLabel())).append(" • ")
                        .append(stamp(a.getStartTime())).append("\n");
            }
        }
        if (shown == 0) return "No confirmed or checked-in visits in loaded records.";
        return "Active visits (" + shown + "):\n" + b.toString().trim() + bounded(list.size());
    }

    private String formatServiceRecords(List<ServiceRecordModel> list) {
        StringBuilder b = new StringBuilder();
        int shown = 0;
        for (ServiceRecordModel r : list) {
            if (org != null && !org.isEmpty() && !Objects.equals(org, r.getOrganizationId())) continue;
            if (shown++ < 6) {
                b.append("• ").append(safe(r.getServiceName()));
                if (r.getVehicleLabel() != null && !r.getVehicleLabel().isEmpty()) {
                    b.append(" • ").append(r.getVehicleLabel());
                }
                b.append(" • ").append(stamp(r.getCompletedAt())).append("\n");
            }
        }
        if (shown == 0) return "No completed service records found yet.";
        return "Recent completed service records:\n" + b.toString().trim() + bounded(list.size());
    }

    private String formatBays(List<CounterModel> list, String intent, boolean staffScoped) {
        List<CounterModel> filtered = new ArrayList<>();
        for (CounterModel c : list) {
            if (!Objects.equals(Boolean.TRUE, c.getIsActive())) continue;
            if (staffScoped && "BAY_ASSIGNMENT".equals(intent)) {
                if (Objects.equals(uid, c.getAssignedStaffId())) filtered.add(c);
            } else if ("BAY_AVAILABILITY".equals(intent)) {
                if ("AVAILABLE".equals(c.getStatus())) filtered.add(c);
            } else {
                filtered.add(c);
            }
        }
        StringBuilder b = new StringBuilder();
        List<CounterModel> rows = filtered.isEmpty() ? list : filtered;
        if (filtered.isEmpty() && !list.isEmpty()) {
            b.append("No exact matching bays — showing active service bays:\n");
        }
        for (CounterModel c : rows) {
            if (!Objects.equals(Boolean.TRUE, c.getIsActive())) continue;
            b.append(safe(c.getCounterName())).append(" • ").append(safe(c.getStatus()));
            if (Objects.equals(uid, c.getAssignedStaffId())) b.append(" • Assigned to you");
            b.append("\n");
        }
        return b.length() == 0 ? "No active service bays found." : b.toString().trim() + bounded(list.size());
    }

    private String formatServices(List<ServiceModel> list, String intent, List<String> candidates) {
        List<ServiceModel> scoped = new ArrayList<>();
        for (ServiceModel s : list) {
            if (org != null && !org.isEmpty() && !Objects.equals(org, s.getOrganizationId())) continue;
            if ("WALK_IN".equals(intent) && !Objects.equals(Boolean.TRUE, s.getSupportsWalkIns())) continue;
            scoped.add(s);
        }
        List<ServiceModel> matched = new ArrayList<>();
        if (!candidates.isEmpty()) {
            for (ServiceModel s : scoped) {
                if (matchesAnyCandidate(s, candidates)) matched.add(s);
            }
        }
        StringBuilder b = new StringBuilder();
        List<ServiceModel> toShow;
        if (!candidates.isEmpty() && !matched.isEmpty()) {
            b.append("Matching services:\n");
            toShow = matched;
        } else {
            if (!candidates.isEmpty() && !scoped.isEmpty()) {
                b.append("No exact match for ").append(joinComma(candidates)).append(" — showing available services:\n");
            }
            toShow = scoped;
        }
        for (ServiceModel s : toShow) {
            b.append(safe(s.getName()));
            if ("SERVICE_PRICE".equals(intent)) {
                b.append(" • ").append(priceLabel(s));
            } else if ("SERVICE_DURATION".equals(intent)) {
                b.append(" • ").append(durationLabel(s));
            } else if ("SERVICE_COMPATIBILITY".equals(intent)) {
                b.append(" • Vehicles: ").append(s.getSupportedVehicleTypes());
            } else {
                b.append(" • ").append(priceLabel(s)).append(" • ").append(durationLabel(s))
                        .append(" • ").append(s.getSupportedVehicleTypes())
                        .append(Objects.equals(Boolean.TRUE, s.getSupportsWalkIns()) ? " • Walk-in" : "");
            }
            b.append("\n");
        }
        return toShow.isEmpty() ? "No active services found." : b.toString().trim() + bounded(list.size());
    }

    private static boolean matchesAnyCandidate(ServiceModel s, List<String> candidates) {
        String hay = NovaDialogue.normalize(safe(s.getName()) + " " + safe(s.getCategory()) + " " + safe(s.getDescription()));
        for (String cand : candidates) {
            String normCand = NovaDialogue.normalize(cand);
            if (!normCand.isEmpty() && hay.contains(normCand)) return true;
            for (String token : normCand.split(" ")) {
                if (token.length() >= 3 && hay.contains(token)) return true;
            }
        }
        return false;
    }

    private static String priceLabel(ServiceModel s) {
        return s.getPriceMinorUnits() == null
                ? "Price not recorded"
                : String.format(Locale.ROOT, "PKR %.2f", s.getPriceMinorUnits() / 100d);
    }

    private static String durationLabel(ServiceModel s) {
        return s.getEstimatedDurationMinutes() == null
                ? "Duration not recorded"
                : s.getEstimatedDurationMinutes() + " min";
    }

    private static List<String> extractServiceCandidates(Map<String, Object> entities) {
        Object raw = entities.get("service_candidates");
        if (!(raw instanceof List<?>)) return Collections.emptyList();
        List<String> out = new ArrayList<>();
        for (Object item : (List<?>) raw) if (item != null) out.add(item.toString());
        return out;
    }

    private static int extractMaxCount(Map<String, Object> entities) {
        Object raw = entities.get("history_count_range");
        if (raw instanceof List<?>) {
            List<?> list = (List<?>) raw;
            if (!list.isEmpty()) {
                Object last = list.get(list.size() - 1);
                if (last instanceof Number) return Math.max(1, Math.min(50, ((Number) last).intValue()));
            }
        }
        return 0;
    }

    private static String formatEntities(Map<String, Object> entities) {
        if (entities == null || entities.isEmpty()) return "";
        List<String> parts = new ArrayList<>();
        List<String> services = extractServiceCandidates(entities);
        if (!services.isEmpty()) parts.add("Service: " + joinComma(services));
        if (entities.get("requested_day_text") != null) parts.add("Day: " + entities.get("requested_day_text"));
        if (entities.get("requested_period") != null) parts.add("Time: " + entities.get("requested_period"));
        Object timeObj = entities.get("time_candidates");
        if (timeObj instanceof List<?>) {
            List<?> t = (List<?>) timeObj;
            if (!t.isEmpty()) parts.add("Clock: " + t);
        }
        if (entities.get("requested_color") != null) parts.add("Color: " + entities.get("requested_color"));
        if (entities.get("requested_model_year") != null) parts.add("Year: " + entities.get("requested_model_year"));
        return joinComma(parts);
    }

    private static String joinComma(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(items.get(i));
        }
        return sb.toString();
    }
}
