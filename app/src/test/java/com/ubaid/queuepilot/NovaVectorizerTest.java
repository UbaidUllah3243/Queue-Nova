package com.ubaid.queuepilot;
import com.ubaid.queuepilot.ai.NovaVectorizer;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class NovaVectorizerTest {
    @Test public void binaryAndSeparateNormalization(){
        Map<String,Integer> w=new HashMap<>(), c=new HashMap<>();
        w.put("w:oil",0);w.put("b:oil oil",1);c.put("c:^o",0);c.put("c:l$",1);
        NovaVectorizer e=new NovaVectorizer(w,c,new float[]{3,4},new float[]{5,12},1,1);
        assertArrayEquals(new float[]{.6f,.8f,5f/13,12f/13},e.encode("ＯＩＬ oil oil"),1e-6f);
        assertArrayEquals(new float[]{0,0,0,0},e.encode("!!!"),0f);
    }
}
