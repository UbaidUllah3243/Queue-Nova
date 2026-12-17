package com.ubaid.queuepilot.domain;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;
import java.util.function.LongSupplier;

/** API 24 compatible. Capture now once per projection. Never used to grant server authority. */
public final class BusinessClock {
    public static final String PILOT_ZONE = "Asia/Karachi";
    public static final BusinessClock PILOT = new BusinessClock(PILOT_ZONE, System::currentTimeMillis);
    private final TimeZone zone;
    private final LongSupplier source;

    public BusinessClock(String zoneId, LongSupplier source) {
        zone = TimeZone.getTimeZone(zoneId);
        if (!zoneId.equals(zone.getID())) throw new IllegalArgumentException("Unknown center time zone");
        this.source = source;
    }
    public long now() { return source.getAsLong(); }
    public String day(long instant) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);
        f.setTimeZone(zone);
        return f.format(instant);
    }
    public long midnight(long instant, int days) {
        Calendar c = Calendar.getInstance(zone,Locale.ROOT);
        c.setTimeInMillis(instant);
        c.add(Calendar.DAY_OF_MONTH,days);
        c.set(Calendar.HOUR_OF_DAY,0);
        c.set(Calendar.MINUTE,0);
        c.set(Calendar.SECOND,0);
        c.set(Calendar.MILLISECOND,0);
        return c.getTimeInMillis();
    }
}
