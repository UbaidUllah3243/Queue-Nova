package com.ubaid.queuepilot.fragments.admin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReportWriterTest {
    @Test public void destinationMayDisappearOrRevokeAccess() {
        assertFalse(ReportWriter.save(() -> null, "data"));
        assertFalse(ReportWriter.save(() -> { throw new SecurityException(); }, "data"));
    }

    @Test public void failureDuringWriteOrCloseNeverReportsSuccess() {
        for (boolean duringWrite : new boolean[]{true, false}) {
            boolean[] closed = {false};
            assertFalse(ReportWriter.save(() -> new OutputStream() {
                @Override public void write(int b) throws IOException {
                    if (duringWrite) throw new IOException("full");
                }
                @Override public void close() throws IOException {
                    closed[0] = true;
                    if (!duringWrite) throw new IOException("commit failed");
                }
            }, "data"));
            assertTrue(closed[0]);
        }
    }

    @Test public void successfulRetryPreservesCsvBytes() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        String report = "Metric,Value\r\nService,All\r\n";
        assertTrue(ReportWriter.save(() -> bytes, report));
        assertEquals(report, bytes.toString("UTF-8"));
    }
}
