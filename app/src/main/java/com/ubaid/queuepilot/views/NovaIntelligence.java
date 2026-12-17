package com.ubaid.queuepilot.views;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import com.ubaid.queuepilot.R;

/** Presentation boundary only. No conversation data or message submission. */
public final class NovaIntelligence {
    private NovaIntelligence() {}
    public interface Availability { boolean available(); }
    public static final Availability STATUS = () -> false;

    public static void show(ViewGroup parent, @StringRes int guidance) {
        View area = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.layout_nova_chat_preview, parent, false);
        ViewCompat.setAccessibilityHeading(area.findViewById(R.id.intelligenceState), true);
        ((TextView) area.findViewById(R.id.workspaceGuidance)).setText(guidance);
        parent.addView(area);
    }
}
