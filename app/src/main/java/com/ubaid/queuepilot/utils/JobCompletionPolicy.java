package com.ubaid.queuepilot.utils;

/** Shared client validation; Firestore independently validates all persisted fields. */
public final class JobCompletionPolicy {
    public static final long MAX_ODOMETER_KM=10_000_000L;
    private JobCompletionPolicy() {}
    public static boolean valid(String notes,Long odometerKm){
        return notes!=null && notes.length()<=1000 &&
            (odometerKm==null || odometerKm>=0 && odometerKm<=MAX_ODOMETER_KM);
    }
}
