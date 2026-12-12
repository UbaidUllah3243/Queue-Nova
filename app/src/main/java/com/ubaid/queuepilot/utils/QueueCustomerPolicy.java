package com.ubaid.queuepilot.utils;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
public final class QueueCustomerPolicy {
    private QueueCustomerPolicy() {}
    public static String today(long now) { SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US); f.setTimeZone(TimeZone.getTimeZone("Asia/Karachi")); return f.format(new Date(now)); }
    public static String number(long n) { if(n<1)throw new IllegalArgumentException("Invalid sequence"); return "Q-"+n; }
    public static boolean capacity(Long issued,Long cap) { return issued!=null&&cap!=null&&issued>=0&&cap>0&&issued<cap; }
    public static long earlierBound(Long sequence,Long waiting) { if(sequence==null||waiting==null||sequence<1||waiting<1)return -1; return Math.min(sequence-1,waiting-1); }
    public static long workload(Long sequence,Long waiting,Long duration) { long n=earlierBound(sequence,waiting); if(n<0||duration==null||duration<1||duration>480||n>1000)return -1; return n*duration; }
    public static boolean countersChanged(Long beforeIssued,Long beforeWaiting,Long nowIssued,Long nowWaiting) {
        return beforeIssued!=null && beforeWaiting!=null && nowIssued!=null && nowWaiting!=null
            && beforeIssued>=0 && beforeWaiting>=0 && nowIssued>=beforeIssued && nowWaiting>=0
            && (!beforeIssued.equals(nowIssued) || !beforeWaiting.equals(nowWaiting));
    }
    public static boolean cancellable(String status) { return "WAITING".equals(status); }
}
