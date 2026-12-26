package com.ubaid.queuepilot.fragments.admin;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.ubaid.queuepilot.R;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Native accessible report bars. A 30-day range is grouped into six five-day totals. */
final class AdminTrendView {
    private AdminTrendView() {}
    private static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    static void add(LinearLayout parent,Map<String,Integer> daily){
        Context c=parent.getContext();
        LinearLayout card=(LinearLayout)android.view.LayoutInflater.from(c).inflate(R.layout.item_admin_trend,parent,false);
        LinearLayout columns=card.findViewById(R.id.admin_trend_columns);
        TextView caption=card.findViewById(R.id.admin_trend_caption);
        List<Map.Entry<String,Integer>> days=new ArrayList<>(daily.entrySet());
        int group=days.size()>7?5:1;
        List<Integer> counts=new ArrayList<>();List<String> labels=new ArrayList<>();List<String> full=new ArrayList<>();int max=0;
        for(int i=0;i<days.size();i+=group){int end=Math.min(i+group,days.size())-1;int sum=0;for(int j=i;j<=end;j++)sum+=days.get(j).getValue();String start=days.get(i).getKey(),finish=days.get(end).getKey();counts.add(sum);labels.add(group==1?start.substring(5):start.substring(5)+"\n"+finish.substring(5));full.add(group==1?start:start+" to "+finish);max=Math.max(max,sum);}
        caption.setText(max==0?"No issued tokens in the returned records.":group==1?"Tokens issued per day • busiest day: "+max:"Five-day totals • largest group: "+max);
        for(int i=0;i<counts.size();i++){
            int count=counts.get(i);LinearLayout col=new LinearLayout(c);col.setOrientation(LinearLayout.VERTICAL);col.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);columns.addView(col,new LinearLayout.LayoutParams(0,-2,1));
            TextView value=text(c,String.valueOf(count),R.style.TextAppearance_QueueNova_Caption,R.color.nova_on_surface);col.addView(value,new LinearLayout.LayoutParams(-1,-2));
            View bar=new View(c);GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{ContextCompat.getColor(c,R.color.nova_brand_indigo),ContextCompat.getColor(c,R.color.nova_secondary)});bg.setCornerRadius(dp(c,5));bar.setBackground(bg);int height=count==0?1:Math.max(2,Math.round(88f*count/Math.max(1,max)));LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(c,22),dp(c,height));bp.topMargin=dp(c,4);col.addView(bar,bp);
            TextView label=text(c,labels.get(i),R.style.TextAppearance_QueueNova_Label,R.color.nova_on_surface_variant);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(c,4);col.addView(label,lp);
            value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);col.setContentDescription(full.get(i)+": "+count+" tokens issued");col.setFocusable(true);
        }
        parent.addView(card);
    }
    private static TextView text(Context c,String value,int textAppearance,int color){TextView t=new TextView(c);t.setText(value);t.setTextAppearance(textAppearance);t.setGravity(Gravity.CENTER);t.setTextColor(ContextCompat.getColor(c,color));return t;}
}
