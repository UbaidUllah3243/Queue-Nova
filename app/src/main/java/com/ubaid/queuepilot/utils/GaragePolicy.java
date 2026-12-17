package com.ubaid.queuepilot.utils;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class GaragePolicy {
    public static final List<String> TYPES = Collections.unmodifiableList(Arrays.asList("CAR","MOTORCYCLE","SUV","VAN","PICKUP","OTHER"));
    public static final List<String> FUELS = Collections.unmodifiableList(Arrays.asList("PETROL","DIESEL","HYBRID","ELECTRIC","CNG","OTHER"));
    private GaragePolicy() {}
    public static String clean(String s) { return s == null ? "" : s.trim(); }
    public static String registration(String s) { return clean(s).toUpperCase(Locale.ROOT); }
    public static Long year(String s, int currentYear) {
        try { if (!clean(s).matches("[0-9]{4}")) return null; long y=Long.parseLong(clean(s)); return y>=1900 && y<=currentYear+1L ? y : null; }
        catch (NumberFormatException e) { return null; }
    }
    private static boolean length(String s,int min,int max){int n=clean(s).length();return n>=min&&n<=max;}
    public static boolean valid(String make,String model,Long year,String reg,String type,String fuel,String color,int currentYear) {
        String r=registration(reg);
        return length(make,1,80)&&length(model,1,80)&&year!=null&&year>=1900&&year<=currentYear+1L
            &&r.length()>=2&&r.length()<=20&&r.matches("[A-Z0-9 -]+")&&r.matches(".*[A-Z0-9].*")
            &&TYPES.contains(type)&&FUELS.contains(fuel)&&length(color,0,50);
    }
    public static boolean matches(String query,String... fields){
        String q=clean(query).toLowerCase(Locale.ROOT); if(q.isEmpty())return true;
        StringBuilder b=new StringBuilder(); for(String f:fields)b.append(clean(f).toLowerCase(Locale.ROOT)).append(' ');
        for(String term:q.split("\\s+"))if(b.indexOf(term)<0)return false; return true;
    }
    public static boolean selectable(Boolean active,String type,List<String> supported){return Boolean.TRUE.equals(active)&&TYPES.contains(type)&&com.ubaid.queuepilot.domain.Decisions.compatible(supported,type);}
}
