package com.kvpn.app;
import android.content.Context;import android.view.View;import android.widget.LinearLayout;

/** Fit the portrait dashboard to the inset-adjusted space, without a scrolling parent. */
final class ResponsiveHomeLayout extends LinearLayout {
 private View header,status,stage,power,location,duration,dock,network,stats,profile;
 ResponsiveHomeLayout(Context context){super(context);}
 void bind(View h,View s,View progress,View control,View exit,View time,View bottom,View route,View counters,View footer){header=h;status=s;stage=progress;power=control;location=exit;duration=time;dock=bottom;network=route;stats=counters;profile=footer;}
 private int px(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private void height(View view,int dp){var p=view.getLayoutParams();int value=px(dp);if(p.height!=value){p.height=value;view.setLayoutParams(p);}}
 @Override protected void onMeasure(int width,int height){
  if(header!=null&&MeasureSpec.getMode(height)!=MeasureSpec.UNSPECIFIED){float available=MeasureSpec.getSize(height)/getResources().getDisplayMetrics().density;boolean compact=available<620,small=available<500;
   height(header,48);height(status,small?24:compact?30:40);height(stage,small?20:compact?28:36);height(location,small?24:compact?40:56);height(duration,small?0:compact?24:36);
   if(status instanceof android.view.ViewGroup){var chip=((android.view.ViewGroup)status).getChildAt(0);height(chip,small?24:compact?30:40);chip.setPadding(px(16),px(small?2:compact?4:10),px(16),px(small?2:compact?4:10));}
   if(stage instanceof android.view.ViewGroup){var label=(android.widget.TextView)((android.view.ViewGroup)stage).getChildAt(0);label.setPadding(0,px(small?2:4),0,0);label.setMaxLines(small?1:2);}
   if(location instanceof android.widget.TextView){var label=(android.widget.TextView)location;label.setMaxLines(small?1:3);label.setEllipsize(android.text.TextUtils.TruncateAt.END);}
   location.setPadding(0,0,0,px(small?0:8));
   int networkHeight=small?48:compact?56:64,statsHeight=small?52:compact?64:76,footer=compact?0:32;profile.setVisibility(compact?GONE:VISIBLE);height(profile,footer);height(network,networkHeight);height(stats,statsHeight);
   LinearLayout bottom=(LinearLayout)dock;for(int i=0;i<bottom.getChildCount();i++){View child=bottom.getChildAt(i);if(child!=network&&child!=stats&&child!=profile)height(child,small?4:compact?6:i==1?8:10);}
   int gaps=small?8:compact?12:18;height(dock,networkHeight+statsHeight+footer+gaps);
   for(int i=0;i<getChildCount();i++){View child=getChildAt(i);if(child.getClass()==View.class)height(child,small?0:compact?6:i==1?14:12);}
   setPadding(px(8),px(small?2:6),px(8),px(small?2:8));
   network.setPadding(px(14),px(small?6:10),px(14),px(small?6:10));LinearLayout cards=(LinearLayout)stats;for(int i=0;i<cards.getChildCount();i++){View card=cards.getChildAt(i);if(card instanceof LinearLayout)card.setPadding(px(14),px(small?5:compact?8:12),px(14),px(small?5:compact?8:12));}
  }super.onMeasure(width,height);
 }
}
