package com.ubaid.queuepilot.ai;

import org.junit.BeforeClass;
import org.junit.Test;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import static org.junit.Assert.*;

/**
 * Verifies real-weight parity of Java NovaVectorizer + NovaClassifier.decide + NovaDialogue
 * against the exported assets/nova files, linear_model.npz weights, and the V16/V17/V18/V19
 * Python dialogue regression suites (no Firebase or Android device required).
 */
public class NovaV19RegressionParityTest {

    private static File repoRoot;
    private static NovaVectorizer vectorizer;
    private static String[] labels;
    private static float[] weights; // [numLabels * dim] row-major
    private static float[] bias;    // [numLabels]
    private static int dim;
    private static double threshold, margin, oodThreshold, oodMargin;
    private static NovaDialogue.Classifier realClassifier;

    @BeforeClass
    public static void loadRealV19Model() throws Exception {
        File cwd = new File(".").getCanonicalFile();
        repoRoot = new File(cwd, "src/main/assets/nova").isDirectory() ? cwd.getParentFile() : cwd;
        File assetsDir = new File(repoRoot, "app/src/main/assets/nova");
        assertTrue("Expected assets/nova directory at " + assetsDir, assetsDir.isDirectory());

        Map<String, Object> meta = asObject(parseJson(readUtf8(new File(assetsDir, "metadata.json"))));
        Map<String, Object> policy = asObject(parseJson(readUtf8(new File(assetsDir, "policy.json"))));
        List<Object> labelList = asArray(parseJson(readUtf8(new File(assetsDir, "labels.json"))));
        labels = new String[labelList.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = String.valueOf(labelList.get(i));

        Map<String, Integer> wordVocab = asIntMap(parseJson(readUtf8(new File(assetsDir, "word_vocabulary.json"))));
        Map<String, Integer> charVocab = asIntMap(parseJson(readUtf8(new File(assetsDir, "char_vocabulary.json"))));
        float[] wordIdf = readFloat32Le(new File(assetsDir, "word_idf.f32le"));
        float[] charIdf = readFloat32Le(new File(assetsDir, "char_idf.f32le"));
        dim = wordIdf.length + charIdf.length;
        assertEquals(23409, dim);
        assertEquals(40, labels.length);

        vectorizer = new NovaVectorizer(
                wordVocab, charVocab, wordIdf, charIdf,
                ((Number) meta.get("word_weight")).doubleValue(),
                ((Number) meta.get("char_weight")).doubleValue());

        threshold = ((Number) policy.get("threshold")).doubleValue();
        margin = ((Number) policy.get("margin")).doubleValue();
        oodThreshold = ((Number) policy.get("ood_threshold")).doubleValue();
        oodMargin = ((Number) policy.get("ood_margin")).doubleValue();

        File npz = new File(repoRoot, "ai-training/models/linear_model.npz");
        assertTrue("Expected linear_model.npz at " + npz, npz.isFile());
        try (ZipFile zip = new ZipFile(npz)) {
            weights = readNpyFloat32(zip, "weights.npy");
            bias = readNpyFloat32(zip, "bias.npy");
        }
        assertEquals(labels.length * dim, weights.length);
        assertEquals(labels.length, bias.length);

        realClassifier = text -> {
            float[] x = vectorizer.encode(text);
            float[] probs = predictSoftmax(x);
            return NovaClassifier.decide(text, probs, labels, threshold, margin, oodThreshold, oodMargin);
        };
    }

    @Test
    public void matchesAll12InstrumentedModelReferenceQueries() {
        assertModelDecision("what is my token status", "TOKEN_STATUS", true, false);
        assertModelDecision("kitna time reh gya meri turn main", "WAITING_TIME", true, false);
        assertModelDecision("show my upcoming appointments", "APPOINTMENT_STATUS", false, false);
        assertModelDecision("cancel my appointment", "CANCEL_APPOINTMENT", true, false);
        assertModelDecision("which services are available", "SERVICE_LIST", false, false);
        assertModelDecision("how much is an oil change", "SERVICE_PRICE", true, false);
        assertModelDecision("show my registered vehicle", "VIEW_VEHICLES", true, false);
        assertModelDecision("can you tell me about weather", "OUT_OF_DOMAIN", false, false);
        assertModelDecision("hi how are you", "GREETING", true, false);
        assertModelDecision("password bhol gya", "PASSWORD_RESET", true, false);
        assertModelDecision("ＴＯＫＥＮ １２", "TOKEN_STATUS", false, false);
        assertModelDecision("!!!", "OUT_OF_DOMAIN", false, false);
    }

    @Test
    public void v17ConversationsPass100Percent() throws Exception {
        List<Object> scenarios = asArray(parseJson(readUtf8(new File(repoRoot, "ai-training/V17_Conversations.json"))));
        List<String> failures = runDialogueScenarios(scenarios);
        assertTrue("V17 conversation failures:\n" + String.join("\n", failures), failures.isEmpty());
    }

    @Test
    public void v16StateTestsPass100Percent() throws Exception {
        List<Object> raw = asArray(parseJson(readUtf8(new File(repoRoot, "ai-training/v16_evaluation/conversation/v16_state_tests.json"))));
        List<Object> scenarios = new ArrayList<>();
        for (Object item : raw) {
            Map<String, Object> src = asObject(item);
            Map<String, Object> sc = new LinkedHashMap<>();
            sc.put("name", src.get("name"));
            List<Object> turns = new ArrayList<>();
            for (Object tObj : asArray(src.get("trace"))) {
                Map<String, Object> tr = asObject(tObj);
                Map<String, Object> turn = new LinkedHashMap<>();
                turn.put("text", tr.get("text"));
                turn.put("modes", Collections.singletonList(tr.get("expected_mode")));
                Object expIntent = tr.get("expected_intent");
                turn.put("intents", expIntent == null ? Collections.emptyList() : Collections.singletonList(expIntent));
                turns.add(turn);
            }
            sc.put("turns", turns);
            scenarios.add(sc);
        }
        List<String> failures = runDialogueScenarios(scenarios);
        assertTrue("V16 state test failures:\n" + String.join("\n", failures), failures.isEmpty());
    }

    @Test
    public void v18RegressionCasesPass100Percent() throws Exception {
        List<Object> scenarios = asArray(parseJson(readUtf8(new File(repoRoot, "ai-training/V18_Regression_Cases.json"))));
        List<String> failures = runDialogueScenarios(scenarios);
        assertTrue("V18 regression failures:\n" + String.join("\n", failures), failures.isEmpty());
    }

    @Test
    public void v19NewCasesMatchOrExceedPythonV19Baseline() throws Exception {
        List<Object> scenarios = asArray(parseJson(readUtf8(new File(repoRoot, "ai-training/V19_New_Cases.json"))));
        int passedScenarios = 0;
        int passedTurns = 0;
        int totalTurns = 0;
        List<String> failures = new ArrayList<>();
        NovaDialogue d = new NovaDialogue(realClassifier);
        for (Object scObj : scenarios) {
            Map<String, Object> sc = asObject(scObj);
            String name = String.valueOf(sc.get("name"));
            d.reset();
            boolean scOk = true;
            for (Object tObj : asArray(sc.get("turns"))) {
                totalTurns++;
                String err = checkTurn(d, name, asObject(tObj));
                if (err == null) {
                    passedTurns++;
                } else {
                    scOk = false;
                    failures.add(err);
                }
            }
            if (scOk) passedScenarios++;
        }
        assertEquals(30, totalTurns);
        // Python V19 reference scores 9/11 scenarios and 28/30 turns on V19_New_Cases.json.
        assertTrue("Expected >= 9/11 scenarios passed (got " + passedScenarios + "), failures:\n"
                + String.join("\n", failures), passedScenarios >= 9);
        assertTrue("Expected >= 28/30 turns passed (got " + passedTurns + "), failures:\n"
                + String.join("\n", failures), passedTurns >= 28);
    }

    private static void assertModelDecision(String query, String expected, boolean accepted, boolean redirect) {
        NovaClassifier.Decision result = realClassifier.classify(query);
        assertEquals(query, expected, result.intent);
        assertEquals(query, accepted, result.accepted);
        assertEquals(query, redirect, result.redirect);
    }

    private static List<String> runDialogueScenarios(List<Object> scenarios) {
        List<String> failures = new ArrayList<>();
        NovaDialogue d = new NovaDialogue(realClassifier);
        for (Object scObj : scenarios) {
            Map<String, Object> sc = asObject(scObj);
            String name = String.valueOf(sc.get("name"));
            d.reset();
            for (Object tObj : asArray(sc.get("turns"))) {
                String err = checkTurn(d, name, asObject(tObj));
                if (err != null) failures.add(err);
            }
        }
        return failures;
    }

    private static String checkTurn(NovaDialogue d, String scenario, Map<String, Object> turn) {
        String text = String.valueOf(turn.get("text"));
        NovaDialogue.Response r = d.respond(text);
        if (r.executionPerformed) return scenario + " | '" + text + "' executed an action!";

        List<Object> modes = asArray(turn.get("modes"));
        if (!modes.contains(r.mode.name())) {
            return scenario + " | '" + text + "' expected mode " + modes + " got " + r.mode + " intents=" + r.intents;
        }
        Object reqIntentsObj = turn.get("intents");
        if (reqIntentsObj instanceof List<?>) {
            for (Object req : (List<?>) reqIntentsObj) {
                if (!r.intents.contains(String.valueOf(req))) {
                    return scenario + " | '" + text + "' missing intent " + req + " in " + r.intents;
                }
            }
        }
        Object anyIntentObj = turn.get("any_intent");
        if (anyIntentObj instanceof List<?> && !((List<?>) anyIntentObj).isEmpty()) {
            boolean any = false;
            for (Object cand : (List<?>) anyIntentObj) {
                if (r.intents.contains(String.valueOf(cand))) { any = true; break; }
            }
            if (!any) return scenario + " | '" + text + "' expected any of " + anyIntentObj + " got " + r.intents;
        }
        if (Boolean.TRUE.equals(turn.get("no_intents")) && !r.intents.isEmpty()) {
            return scenario + " | '" + text + "' expected no intents got " + r.intents;
        }
        Object entitiesObj = turn.get("entities");
        if (entitiesObj instanceof Map<?, ?>) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) entitiesObj).entrySet()) {
                Object actualVal = r.entities.get(String.valueOf(e.getKey()));
                if (!valuesEqual(e.getValue(), actualVal)) {
                    return scenario + " | '" + text + "' entity '" + e.getKey()
                            + "' expected=" + e.getValue() + " actual=" + actualVal;
                }
            }
        }
        return null;
    }

    private static boolean valuesEqual(Object expected, Object actual) {
        if (expected instanceof Number && actual instanceof Number) {
            return ((Number) expected).doubleValue() == ((Number) actual).doubleValue();
        }
        return Objects.equals(expected, actual);
    }

    private static float[] predictSoftmax(float[] x) {
        double[] logits = new double[labels.length];
        double max = Double.NEGATIVE_INFINITY;
        for (int c = 0; c < labels.length; c++) {
            double sum = bias[c];
            int row = c * dim;
            for (int j = 0; j < dim; j++) {
                float v = x[j];
                if (v != 0f) sum += v * (double) weights[row + j];
            }
            logits[c] = sum;
            if (sum > max) max = sum;
        }
        double denom = 0.0;
        for (int c = 0; c < labels.length; c++) {
            logits[c] = Math.exp(logits[c] - max);
            denom += logits[c];
        }
        float[] probs = new float[labels.length];
        for (int c = 0; c < labels.length; c++) probs[c] = (float) (logits[c] / denom);
        return probs;
    }

    private static String readUtf8(File f) throws IOException {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    private static float[] readFloat32Le(File f) throws IOException {
        byte[] raw = Files.readAllBytes(f.toPath());
        FloatBuffer fb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
        float[] out = new float[fb.remaining()];
        fb.get(out);
        return out;
    }

    private static float[] readNpyFloat32(ZipFile zip, String entryName) throws IOException {
        ZipEntry entry = zip.getEntry(entryName);
        assertNotNull("Missing " + entryName + " in npz", entry);
        byte[] data;
        try (InputStream in = zip.getInputStream(entry); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            data = out.toByteArray();
        }
        assertEquals((byte) 0x93, data[0]);
        int major = data[6] & 0xFF;
        int headerLen;
        int offset;
        if (major == 1) {
            headerLen = (data[8] & 0xFF) | ((data[9] & 0xFF) << 8);
            offset = 10 + headerLen;
        } else {
            headerLen = ByteBuffer.wrap(data, 8, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
            offset = 12 + headerLen;
        }
        String header = new String(data, major == 1 ? 10 : 12, headerLen, StandardCharsets.US_ASCII);
        assertTrue("Expected float32 in " + entryName + " header=" + header, header.contains("'<f4'"));
        FloatBuffer fb = ByteBuffer.wrap(data, offset, data.length - offset)
                .order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
        float[] out = new float[fb.remaining()];
        fb.get(out);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObject(Object o) { return (Map<String, Object>) o; }

    @SuppressWarnings("unchecked")
    private static List<Object> asArray(Object o) { return (List<Object>) o; }

    private static Map<String, Integer> asIntMap(Object o) {
        Map<String, Object> raw = asObject(o);
        Map<String, Integer> out = new HashMap<>(raw.size() * 2);
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            out.put(e.getKey(), ((Number) e.getValue()).intValue());
        }
        return out;
    }

    private static Object parseJson(String src) {
        return new MiniJson(src).parseValue();
    }

    private static final class MiniJson {
        private final String s;
        private int pos;

        MiniJson(String s) { this.s = s; }

        Object parseValue() {
            skipWs();
            char c = s.charAt(pos);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't') { pos += 4; return Boolean.TRUE; }
            if (c == 'f') { pos += 5; return Boolean.FALSE; }
            if (c == 'n') { pos += 4; return null; }
            return parseNumber();
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++; // '{'
            skipWs();
            if (s.charAt(pos) == '}') { pos++; return map; }
            while (true) {
                skipWs();
                String key = parseString();
                skipWs();
                pos++; // ':'
                map.put(key, parseValue());
                skipWs();
                char c = s.charAt(pos++);
                if (c == '}') return map;
            }
        }

        private List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            pos++; // '['
            skipWs();
            if (s.charAt(pos) == ']') { pos++; return list; }
            while (true) {
                list.add(parseValue());
                skipWs();
                char c = s.charAt(pos++);
                if (c == ']') return list;
            }
        }

        private String parseString() {
            pos++; // '"'
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    char esc = s.charAt(pos++);
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            pos += 4;
                            break;
                        default: sb.append(esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private Number parseNumber() {
            int start = pos;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') pos++;
                else break;
            }
            String num = s.substring(start, pos);
            if (num.indexOf('.') >= 0 || num.indexOf('e') >= 0 || num.indexOf('E') >= 0) {
                return Double.parseDouble(num);
            }
            long v = Long.parseLong(num);
            return (v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE) ? (int) v : v;
        }

        private void skipWs() {
            while (pos < s.length() && s.charAt(pos) <= ' ') pos++;
        }
    }
}
