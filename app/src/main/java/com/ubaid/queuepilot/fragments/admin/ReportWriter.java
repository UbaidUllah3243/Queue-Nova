package com.ubaid.queuepilot.fragments.admin;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

final class ReportWriter {
    interface Destination { OutputStream open() throws IOException; }

    private ReportWriter() {}

    static boolean save(Destination destination, String report) {
        try (OutputStream stream = destination.open()) {
            if (stream == null) return false;
            stream.write(report.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | SecurityException failure) {
            return false;
        }
        return true;
    }
}
