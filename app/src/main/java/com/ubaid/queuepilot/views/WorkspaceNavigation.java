package com.ubaid.queuepilot.views;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import androidx.core.widget.NestedScrollView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.ubaid.queuepilot.R;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** A separate, bounded trail per verified workspace. Never accepts an external route. */
public final class WorkspaceNavigation<P extends Enum<P>> {
    private final Map<P,Integer> tabs = new LinkedHashMap<>();
    private final RouteTrail<P> trail;
    private final BottomNavigationView bar;
    private final NestedScrollView scroll;
    private final EditText search;
    private final Consumer<P> open;
    private final P home;
    private Bundle offsets = new Bundle();
    private final Map<P,String> filters = new LinkedHashMap<>();
    private boolean selecting;
    private P current;
    private View.OnLayoutChangeListener pending;

    public WorkspaceNavigation(View root, P home, Consumer<P> open) {
        this.home = home;
        trail = new RouteTrail<>(home);
        this.open = open;
        bar = root.findViewById(R.id.dashNav);
        // MainActivity pads the complete workspace for system bars and the IME.
        // Material's default bottom inset would reserve that same space a second time.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bar, (view, insets) -> insets);
        scroll = root.findViewById(R.id.dashScroll);
        search = root.findViewById(R.id.dashSearch);
        android.content.res.Configuration config = root.getResources().getConfiguration();
        if (config.screenWidthDp <= 360 && config.fontScale >= 1.5f) {
            // Preserve scaled typography while keeping long titles such as Appointments together.
            ((android.widget.TextView) root.findViewById(R.id.dashTitle)).setTextSize(23);
        }
        bar.setSaveEnabled(false);
        search.setSaveEnabled(false);
        scroll.setSaveEnabled(false);
        bar.setOnItemSelectedListener(item -> {
            if (selecting) return true;
            for (Map.Entry<P,Integer> tab : tabs.entrySet()) {
                if (tab.getValue() == item.getItemId()) {
                    AtelierMotion.select(bar);
                    open.accept(tab.getKey());
                    return true;
                }
            }
            return false;
        });
        bar.setOnItemReselectedListener(item -> {
            if (!selecting) scroll.scrollTo(0, 0);
        });
    }

    public void tab(P page, int id) { tabs.put(page, id); }

    public void clearSearch() {
        search.setText("");
        scroll.scrollTo(0, 0);
    }

    public void show(P page) {
        if (pending != null) scroll.getChildAt(0).removeOnLayoutChangeListener(pending);
        if (current != null) {
            offsets.putInt(current.name(), scroll.getScrollY());
            filters.put(current, search.getText().toString());
        }
        trail.visit(current, page, tabs.containsKey(page) && !"AI".equals(page.name()));
        if (page != current) {
            AtelierMotion.enter(scroll);
            if (search.hasFocus()) {
                search.clearFocus();
                search.getContext().getSystemService(InputMethodManager.class)
                        .hideSoftInputFromWindow(search.getWindowToken(), 0);
            }
            String filter = filters.get(page);
            if (!android.text.TextUtils.equals(search.getText(), filter == null ? "" : filter)) {
                search.setText(filter);
            }
        }
        current = page;
        Integer id = tabs.get(page);
        bar.setVisibility(id == null ? View.GONE : View.VISIBLE);
        selecting = true;
        try {
            if (id != null && id != bar.getSelectedItemId()) bar.setSelectedItemId(id);
        } finally {
            selecting = false;
        }
        scroll.scrollTo(0, 0);
        int y = offsets.getInt(page.name());
        if (y > 0) {
            pending = (v, l, t, r, b, ol, ot, or, ob) -> {
                if (b - t > scroll.getHeight()) {
                    scroll.scrollTo(0, y);
                    v.removeOnLayoutChangeListener(pending);
                }
            };
            scroll.getChildAt(0).addOnLayoutChangeListener(pending);
        }
    }

    public boolean back() {
        if (current == home) return false;
        open.accept(trail.back());
        return true;
    }

    public void save(Bundle state) {
        state.putStringArrayList("trail", trail.save());
        if (current != null) {
            offsets.putInt(current.name(), scroll.getScrollY());
            filters.put(current, search.getText().toString());
        }
        state.putBundle("scroll", new Bundle(offsets));
        Bundle queries = new Bundle();
        for (Map.Entry<P,String> entry : filters.entrySet()) {
            String query = entry.getValue();
            if (query != null && !query.isEmpty() && query.length() <= 256)
                queries.putString(entry.getKey().name(), query);
        }
        state.putBundle("queries", queries);
    }

    public void restore(Bundle state) {
        current = null;
        trail.restore(state.getStringArrayList("trail"));
        filters.clear();
        Bundle queries = state.getBundle("queries");
        if (queries != null) for (P page : home.getDeclaringClass().getEnumConstants()) {
            String query = queries.getString(page.name());
            if (query != null) filters.put(page, query);
        }
        if (state.getBundle("scroll") != null) offsets = new Bundle(state.getBundle("scroll"));
    }
}
