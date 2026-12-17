package com.ubaid.queuepilot.domain;

import java.util.Collection;
import java.util.Locale;
import java.util.Arrays;

/** Read-only preview of the domain contract. Every consequential command is revalidated by the authority. */
public final class Decisions {
    public enum History { ACTIVE, UPCOMING, PAST, REVIEW }
    public enum Proof { ELIGIBLE, TOO_EARLY, ALREADY_USED, INACTIVE, DENIED }
    public static final long EARLY = 30*60000L, LATE = 15*60000L;
    private Decisions() {}

    public static boolean terminal(String status) {
        return Arrays.asList("COMPLETED","CANCELLED","EXPIRED","NO_SHOW","MISSED","RESCHEDULED").contains(status);
    }
    public static String token(String stored, boolean arrived, long boundary, long now) {
        if (terminal(stored) || "SERVING".equals(stored)) return stored;
        if ("CALLED".equals(stored) && arrived) return stored;
        if (boundary <= 0 || arrived || !("WAITING".equals(stored) || "CALLED".equals(stored))) return "UNKNOWN";
        return now >= boundary ? "EXPIRED" : stored;
    }
    public static String visit(String stored,long start,long now) {
        if (terminal(stored) || "CHECKED_IN".equals(stored)) return stored;
        if (!"CONFIRMED".equals(stored) || start<=0) return "UNKNOWN";
        return now-start>LATE ? "OVERDUE" : stored;
    }
    public static History bucket(String effective) {
        if (terminal(effective) || "OVERDUE".equals(effective)) return History.PAST;
        if ("CONFIRMED".equals(effective)) return History.UPCOMING;
        if ("CHECKED_IN".equals(effective) || liveToken(effective)) return History.ACTIVE;
        return History.REVIEW;
    }
    public static boolean liveToken(String effective) {
        return "WAITING".equals(effective)||"CALLED".equals(effective)||"SERVING".equals(effective);
    }
    public static boolean window(long start,long now) {
        return start>0 && now>=start-EARLY && now-start<=LATE;
    }
    public static boolean tokenTransition(String effective,String next,boolean arrived,boolean holder) {
        if ("WAITING".equals(effective)) return !arrived && !holder && ("CALLED".equals(next)||"CANCELLED".equals(next));
        if (!holder) return false;
        if ("CALLED".equals(effective)) return arrived ? "SERVING".equals(next) :
                "ARRIVAL_VERIFIED".equals(next)||"NO_SHOW".equals(next);
        return "SERVING".equals(effective) && arrived && "COMPLETED".equals(next);
    }
    public static boolean visitTransition(String stored,String next,long start,long end,long now,boolean available,boolean holder) {
        if ("CHECKED_IN".equals(stored)) return holder && "COMPLETED".equals(next);
        if (!"CONFIRMED".equals(stored) || start<=0 || end<=start || holder) return false;
        if ("CHECKED_IN".equals(next)) return available && window(start,now);
        if ("NO_SHOW".equals(next)) return now>=end && now-start>LATE;
        return now<start && ("CANCELLED".equals(next)||"RESCHEDULED".equals(next)&&available);
    }
    public static Proof proof(boolean authorized, String effective, long start, long now, long expires,
                              boolean used, boolean revoked, boolean versionMatches) {
        if (!authorized) return Proof.DENIED;
        if (revoked || !versionMatches || now>=expires || terminal(effective)) return Proof.INACTIVE;
        if (used || "CHECKED_IN".equals(effective) || "SERVING".equals(effective)) return Proof.ALREADY_USED;
        if ("CALLED".equals(effective)) return Proof.ELIGIBLE;
        if ("CONFIRMED".equals(effective) && start>0) {
            if (now<start-EARLY) return Proof.TOO_EARLY;
            if (window(start,now)) return Proof.ELIGIBLE;
        }
        return Proof.INACTIVE;
    }
    public static boolean overlaps(long start,long end,long otherStart,long otherEnd) {
        if (start>=end || otherStart>=otherEnd) throw new IllegalArgumentException("Invalid interval");
        return start<otherEnd && otherStart<end;
    }
    public static String category(String type) {
        return type==null ? "" : type.trim().toUpperCase(Locale.ROOT);
    }
    public static boolean compatible(Collection<String> types,String type) {
        String value=category(type);
        if (types==null || !Arrays.asList("CAR","SUV","MOTORCYCLE","VAN","PICKUP","OTHER").contains(value)) return false;
        for(String allowed:types) if (category(allowed).equals(value)) return true;
        return false;
    }
    public static boolean owns(String uid,String owner) {
        return uid!=null && !uid.isEmpty() && uid.equals(owner);
    }
    public static boolean operator(String role,String uid,String center,String target,Collection<String> services,
                                   String service,String assigned,boolean active) {
        return active && owns(center,target) && uid!=null && !uid.isEmpty() &&
            ("ADMIN".equals(role) || "STAFF".equals(role) && owns(uid,assigned) && service!=null &&
                    services!=null && services.contains(service));
    }
    public static boolean editable(boolean occupied,int commitments,long expected,long current) {
        return !occupied && commitments==0 && expected>=0 && current==expected;
    }
    public static int priority(String effective,boolean arrived,boolean assigned,boolean eligible) {
        if (!assigned) return Integer.MAX_VALUE;
        if ("SERVING".equals(effective)||"CHECKED_IN".equals(effective)) return 0;
        if ("CALLED".equals(effective)) return arrived?1:2;
        if ("WAITING".equals(effective)&&eligible) return 3;
        if ("CONFIRMED".equals(effective)&&eligible) return 4;
        return Integer.MAX_VALUE;
    }
}
