package com.ubaid.queuepilot.ai;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Exact binary TF-IDF contract from Export_V19_TFLite.py. */
public final class NovaVectorizer {
    private static final Pattern TOKEN=Pattern.compile("[a-z0-9]+");
    private final Map<String,Integer> words, chars;
    private final float[] wordIdf,charIdf;
    private final double wordWeight,charWeight;
    public NovaVectorizer(Map<String,Integer> w,Map<String,Integer> c,float[] wi,float[] ci,double ww,double cw){
        words=w;chars=c;wordIdf=wi;charIdf=ci;wordWeight=ww;charWeight=cw;
        if(w.size()!=wi.length||c.size()!=ci.length)throw new IllegalArgumentException("Vocabulary mismatch");
    }
    public static List<String> tokens(String text){
        List<String> out=new ArrayList<>();
        Matcher m=TOKEN.matcher(Normalizer.normalize(text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT));
        while(out.size()<32&&m.find()){String w=m.group();out.add(w.substring(0,Math.min(48,w.length())));}
        return out;
    }
    public float[] encode(String text){
        List<String> tokens=tokens(text);Set<String> w=new HashSet<>(),c=new HashSet<>();
        for(int i=0;i<tokens.size();i++){
            String t=tokens.get(i);w.add("w:"+t);
            if(i>0)w.add("b:"+tokens.get(i-1)+" "+t);
            String padded="^"+t+"$";
            for(int n=2;n<=5;n++)for(int k=0;k+n<=padded.length();k++)c.add("c:"+padded.substring(k,k+n));
        }
        float[] x=new float[wordIdf.length+charIdf.length];
        fill(x,0,w,words,wordIdf,wordWeight);fill(x,wordIdf.length,c,chars,charIdf,charWeight);
        return x;
    }
    private static void fill(float[] x,int offset,Set<String> features,Map<String,Integer> vocab,float[] idf,double weight){
        double sum=0;
        for(String f:features){Integer i=vocab.get(f);if(i!=null){x[offset+i]=idf[i];}}
        for(int i=0;i<idf.length;i++){double v=x[offset+i];sum+=v*v;}
        if(sum>0){double norm=Math.sqrt(sum);for(int i=0;i<idf.length;i++)x[offset+i]=(float)(x[offset+i]/norm*weight);}
    }
}
