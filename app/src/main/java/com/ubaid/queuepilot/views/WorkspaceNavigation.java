package com.ubaid.queuepilot.views;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import androidx.core.widget.NestedScrollView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.ubaid.queuepilot.R;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** A separate, bounded trail per verified workspace. Never accepts an external route. */
public final class WorkspaceNavigation<P extends Enum<P>> {
    private final Map<P,Integer> tabs = new LinkedHashMap<>();
    private final ArrayList<P> trail = new ArrayList<>();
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
        this.open = open;
        bar = root.findViewById(R.id.dashNav);
        scroll = root.findViewById(R.id.dashScroll);
        search = root.findViewById(R.id.dashSearch);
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
        if (page == home) trail.clear();
        else if (current != null && current != page) {
            if (trail.contains(page)) {
                while (trail.remove(trail.size() - 1) != page) { /* unwind */ }
            } else {
                if (tabs.containsKey(page) && !page.name().equals("AI")) trail.clear();
                trail.add(trail.isEmpty() && tabs.containsKey(page) && !page.name().equals("AI") ? home : current);
            }
        }
        if (page != current) AtelierMotion.enter(scroll);
        current = page;
        search.clearFocus();
        search.getContext().getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.setText(filters.get(page));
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
        open.accept(trail.isEmpty() ? home : trail.get(trail.size() - 1));
        return true;
    }

    public void save(Bundle state) {
        ArrayList<String> names = new ArrayList<>();
        for (P page : trail) names.add(page.name());
        state.putStringArrayList("trail", names);
        if (current != null) offsets.putInt(current.name(), scroll.getScrollY());
        state.putBundle("scroll", new Bundle(offsets));
    }

    public void restore(Bundle state) {
        trail.clear();
        current = null;
        ArrayList<String> names = state.getStringArrayList("trail");
        if (names != null) for (String name : names) {
            P page = Enum.valueOf(home.getDeclaringClass(), name);
            if (!trail.contains(page)) trail.add(page);
        }
        if (state.getBundle("scroll") != null) offsets = new Bundle(state.getBundle("scroll"));
    }
}
