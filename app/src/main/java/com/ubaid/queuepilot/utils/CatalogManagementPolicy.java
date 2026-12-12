package com.ubaid.queuepilot.utils;
import java.math.BigDecimal;
import java.util.*;

/** Validation shared by catalog forms and the repository. Rules independently enforce bounds. */
public final class CatalogManagementPolicy {
    private CatalogManagementPolicy() {}
    public static final List<String> TYPES = Collections.unmodifiableList(Arrays.asList("CAR","MOTORCYCLE","SUV","VAN","PICKUP","OTHER"));
    public static String clean(String s) { return s == null ? "" : s.trim(); }
    public static boolean length(String s,int min,int max) { int n=clean(s).length(); return n>=min && n<=max; }
    public static Long price(String s) {
        String v=clean(s);
        if (!v.matches("[0-9]{1,7}(\\.[0-9]{1,2})?")) return null;
        try { long n=new BigDecimal(v).movePointRight(2).longValueExact(); return n<=100000000L?n:null; }
        catch (ArithmeticException | NumberFormatException e) { return null; }
    }
    public static Long integer(String s,long min,long max) {
        String v=clean(s); if(!v.matches("[0-9]{1,6}")) return null;
        try { long n=Long.parseLong(v); return n>=min&&n<=max?n:null; } catch(NumberFormatException e){return null;}
    }
    public static boolean vehicleTypes(List<String> types) {
        return types!=null&&!types.isEmpty()&&types.size()<=6&&TYPES.containsAll(types)&&new HashSet<>(types).size()==types.size();
    }
    public static boolean organization(String name,String description,String address,String contact) {
        String p=clean(contact);
        return length(name,2,100)&&length(description,0,1000)&&length(address,2,300)&&p.length()<=32
          &&(p.isEmpty()||p.matches("[+]?[0-9][0-9 -]{5,29}[0-9]"));
    }
    public static boolean service(String name,String description,String category,Long price,Long duration,Long capacity,List<String> types,boolean appointments,boolean walkIns,boolean active) {
        return length(name,2,100)&&length(description,0,1000)&&length(category,2,80)
            &&price!=null&&price>=0&&price<=100000000L&&duration!=null&&duration>=5&&duration<=480
            &&capacity!=null&&capacity>=1&&capacity<=1000&&vehicleTypes(types)&&(!active||appointments||walkIns);
    }
}
