package com.ubaid.queuepilot.views;

import java.util.ArrayList;
import java.util.List;

/** Back history for a single verified role. Secondary routes unwind to their caller. */
final class RouteTrail<P extends Enum<P>> {
    private final P home;
    private final ArrayList<P> trail = new ArrayList<>();

    RouteTrail(P home) { this.home = home; }

    void visit(P current, P page, boolean primary) {
        if (page == home) trail.clear();
        else if (current != null && current != page) {
            int previous = trail.indexOf(page);
            if (previous >= 0) trail.subList(previous, trail.size()).clear();
            else if (primary) {
                trail.clear();
                trail.add(home);
            } else trail.add(current);
        }
    }

    P back() { return trail.isEmpty() ? home : trail.get(trail.size() - 1); }

    ArrayList<String> save() {
        ArrayList<String> names = new ArrayList<>();
        for (P page : trail) names.add(page.name());
        return names;
    }

    void restore(List<String> names) {
        trail.clear();
        if (names == null) return;
        for (String name : names) {
            if (name == null) continue;
            try {
                P page = Enum.valueOf(home.getDeclaringClass(), name);
                if (!trail.contains(page)) trail.add(page);
            } catch (IllegalArgumentException obsolete) {
                // A saved destination can disappear between APK versions.
            }
        }
    }
}
