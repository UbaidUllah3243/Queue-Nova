package com.ubaid.queuepilot.utils;

public final class QueueOperatorPolicy {
    private QueueOperatorPolicy() {}
    public static String dailyId(String org,String service,String day) {
        if(org==null||service==null||day==null||!org.matches("[^/~]+")||!service.matches("[^/~]+")||!day.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new IllegalArgumentException("Invalid daily queue ID");
        return org+"~"+service+"~"+day;
    }
    public static boolean canMove(String from,String to) {
        return ("WAITING".equals(from)&&("CALLED".equals(to)||"CANCELLED".equals(to)))
            ||("CALLED".equals(from)&&("SERVING".equals(to)||"NO_SHOW".equals(to)))
            ||("SERVING".equals(from)&&"COMPLETED".equals(to));
    }
    public static boolean terminal(String status) {return "COMPLETED".equals(status)||"NO_SHOW".equals(status)||"CANCELLED".equals(status);}
    public static boolean processing(String status) {return "OPEN".equals(status)||"PAUSED".equals(status);}
    public static boolean canState(String from,String to,long waiting,String lane,boolean today) {
        return waiting>=0&&(("OPEN".equals(from)&&"PAUSED".equals(to))||("PAUSED".equals(from)&&"OPEN".equals(to)&&today)||(processing(from)&&"CLOSED".equals(to)&&waiting==0&&lane==null));
    }
}
