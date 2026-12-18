package com.ubaid.queuepilot.utils;
import java.util.Locale;
/** QR identifiers are references, not authentication credentials. */
public final class PassPolicy {
    private PassPolicy(){}
    private static final String SLOT="[A-Za-z0-9_.-]{1,128}~[0-9]{13}";
    private static final String VISIT=SLOT+"[:][0-9]{1,12}[:][0-9]{1,9}";
    public static String appointmentReference(String id,long seconds,int nanos){if(id==null||!id.matches(SLOT)||seconds<0||nanos<0||nanos>=1000000000)throw new IllegalArgumentException("Invalid visit reference");return id+":"+seconds+":"+nanos;}
    public static String encode(String type,String id){String value="QN1:"+type+":"+id;if(!valid(value))throw new IllegalArgumentException("Invalid pass");return value;}
    public static boolean valid(String value){return value!=null&&(value.matches("QN1:T:[A-Za-z0-9]{20}")||value.matches("QN1:A:"+VISIT));}
    public static String label(String type,String registration){if(type==null||!type.matches("CAR|MOTORCYCLE|SUV|VAN|PICKUP|OTHER")||registration==null)throw new IllegalArgumentException("Invalid vehicle type");String r=registration.trim().toUpperCase(Locale.ROOT);if(!r.matches("[A-Z0-9 -]{2,20}")||!r.matches(".*[A-Z0-9].*"))throw new IllegalArgumentException("Invalid registration");return type+" • "+r;}
    public static boolean canPresentToken(String status, boolean arrived) {
        return !arrived && ("WAITING".equals(status) || "CALLED".equals(status));
    }

    public static boolean tokenActive(String s){return com.ubaid.queuepilot.domain.Decisions.liveToken(s);}
}
