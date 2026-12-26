package com.ubaid.queuepilot.ai;

import android.content.Context;
import android.content.res.AssetManager;
import org.json.*;
import org.tensorflow.lite.Interpreter;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Loads the supplied frozen V19 model; inference never sends text to a network. */
public final class NovaClassifier implements AutoCloseable {
    private static final class ModelAssets {
        final NovaVectorizer encoder;
        final String[] labels;
        final double threshold, margin, oodThreshold, oodMargin;
        final byte[] modelBytes;
        final int inputSize;

        ModelAssets(Context context) throws Exception {
            AssetManager assets = context.getApplicationContext().getAssets();
            JSONObject meta = new JSONObject(string(assets, "metadata.json"));
            JSONObject policy = new JSONObject(string(assets, "policy.json"));
            JSONArray names = new JSONArray(string(assets, "labels.json"));
            labels = new String[names.length()];
            for (int i = 0; i < labels.length; i++) labels[i] = names.getString(i);
            float[] wi = floats(assets, "word_idf.f32le");
            float[] ci = floats(assets, "char_idf.f32le");
            inputSize = wi.length + ci.length;
            encoder = new NovaVectorizer(
                    vocab(assets, "word_vocabulary.json"),
                    vocab(assets, "char_vocabulary.json"),
                    wi, ci,
                    meta.getDouble("word_weight"),
                    meta.getDouble("char_weight"));
            threshold = policy.getDouble("threshold");
            margin = policy.getDouble("margin");
            oodThreshold = policy.getDouble("ood_threshold");
            oodMargin = policy.getDouble("ood_margin");
            modelBytes = bytes(assets, "nova_v19.tflite");
        }
    }

    private static final Object SHARED_LOCK = new Object();
    private static ModelAssets cachedAssets;
    private static NovaClassifier sharedInstance;

    private final Interpreter model;
    private final ModelAssets assets;
    private final boolean shared;
    private final Object inferenceLock = new Object();
    private volatile boolean closed;

    /** Creates an owned classifier instance (useful for isolated tests). */
    public NovaClassifier(Context context) throws Exception {
        this(loadAssets(context), false);
    }

    private NovaClassifier(ModelAssets assets, boolean shared) {
        this.assets = assets;
        this.shared = shared;
        ByteBuffer buffer = ByteBuffer.allocateDirect(assets.modelBytes.length).order(ByteOrder.nativeOrder());
        buffer.put(assets.modelBytes).rewind();
        model = new Interpreter(buffer, new Interpreter.Options().setNumThreads(1));
        if (!Arrays.equals(model.getInputTensor(0).shape(), new int[]{1, assets.inputSize})
                || !Arrays.equals(model.getOutputTensor(0).shape(), new int[]{1, assets.labels.length})) {
            model.close();
            throw new IllegalStateException("Unexpected model contract");
        }
    }

    private static ModelAssets loadAssets(Context context) throws Exception {
        synchronized (SHARED_LOCK) {
            if (cachedAssets == null) {
                cachedAssets = new ModelAssets(context);
            }
            return cachedAssets;
        }
    }

    /** Returns a process-wide cached classifier so vocabularies and TFLite load once. */
    public static NovaClassifier getShared(Context context) throws Exception {
        synchronized (SHARED_LOCK) {
            if (sharedInstance == null || sharedInstance.closed) {
                sharedInstance = new NovaClassifier(loadAssets(context), true);
            }
            return sharedInstance;
        }
    }

    /** Releases the shared interpreter if needed (e.g. during low-memory teardown). */
    public static void releaseShared() {
        synchronized (SHARED_LOCK) {
            if (sharedInstance != null) {
                sharedInstance.closed = true;
                sharedInstance.model.close();
                sharedInstance = null;
            }
        }
    }

    private static byte[] bytes(AssetManager a, String path) throws IOException {
        try (InputStream in = a.open("nova/" + path); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static String string(AssetManager a, String p) throws IOException {
        return new String(bytes(a, p), StandardCharsets.UTF_8);
    }

    private static float[] floats(AssetManager a, String p) throws IOException {
        FloatBuffer b = ByteBuffer.wrap(bytes(a, p)).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
        float[] f = new float[b.remaining()];
        b.get(f);
        return f;
    }

    private static Map<String, Integer> vocab(AssetManager a, String p) throws Exception {
        JSONObject o = new JSONObject(string(a, p));
        Map<String, Integer> map = new HashMap<>(o.length() * 2);
        Iterator<String> keys = o.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            map.put(key, o.getInt(key));
        }
        return map;
    }

    private static String joinSpaces(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(items.get(i));
        }
        return sb.toString();
    }

    public static final class Decision {
        public final String intent;
        public final boolean accepted, redirect;
        public final List<String> choices;
        public final double confidence, margin;

        Decision(String i, boolean a, boolean r, List<String> c) {
            this(i, a, r, c, 0.0, 0.0);
        }

        Decision(String i, boolean a, boolean r, List<String> c, double conf, double gap) {
            intent = i;
            accepted = a;
            redirect = r;
            choices = Collections.unmodifiableList(new ArrayList<>(c));
            confidence = conf;
            margin = gap;
        }
    }

    public Decision classify(String text) {
        if (closed) throw new IllegalStateException("Classifier is closed");
        float[] x = assets.encoder.encode(text);
        float[][] out = new float[1][assets.labels.length];
        synchronized (inferenceLock) {
            if (closed) throw new IllegalStateException("Classifier is closed");
            model.run(new float[][]{x}, out);
        }
        return decide(text, out[0], assets.labels, assets.threshold, assets.margin, assets.oodThreshold, assets.oodMargin);
    }

    static Decision decide(String text, float[] probs, String[] labels,
                           double threshold, double margin, double oodThreshold, double oodMargin) {
        Integer[] order = new Integer[labels.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Float.compare(probs[b], probs[a]));
        int best = order[0];
        double conf = probs[best];
        double gap = order.length > 1 ? conf - probs[order[1]] : conf;
        String label = labels[best];
        boolean ood = "OUT_OF_DOMAIN".equals(label);
        List<String> options = new ArrayList<>(3);
        for (int i : order) {
            if (!"OUT_OF_DOMAIN".equals(labels[i]) && options.size() < 3) options.add(labels[i]);
        }
        String s = joinSpaces(NovaVectorizer.tokens(text));
        if (s.matches(".*\\b(next|agla|agli)\\b.*")
                && s.matches(".*\\b(token|ticket|number|numbr)\\b.*")
                && s.matches(".*\\b(my|mine|mera|meri|me|i)\\b.*")
                && !s.matches(".*\\b(book|join|cancel|delete|remove|history|qr|when|time|minutes|dair)\\b.*")) {
            return new Decision(label, false, false, Arrays.asList("QUEUE_POSITION", "TOKEN_STATUS"), conf, gap);
        }
        boolean finite = !Double.isNaN(conf) && !Double.isInfinite(conf);
        return new Decision(
                label,
                finite && !ood && conf >= threshold && gap >= margin,
                finite && ood && conf >= oodThreshold && gap >= oodMargin,
                options,
                conf,
                gap);
    }

    @Override
    public void close() {
        if (shared) return;
        synchronized (inferenceLock) {
            if (!closed) {
                closed = true;
                model.close();
            }
        }
    }
}
