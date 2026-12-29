package com.kvpn.app;
import android.content.Context;import android.view.View;import android.widget.LinearLayout;

/** Traffic stays at the top; the log fills the middle and the compact switch stays below it. */
final class HomeDashboardLayout extends LinearLayout {
 private View status,power,network,stats,location;
 HomeDashboardLayout(Context context){super(context);setOrientation(VERTICAL);}
 void bind(View status,View power,View network,View stats,View location){this.status=status;this.power=power;this.network=network;this.stats=stats;this.location=location;}
 private int px(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private void height(View v,int n){var params=v.getLayoutParams();if(params.height!=px(n)){params.height=px(n);v.setLayoutParams(params);}}
 @Override protected void onMeasure(int width,int height){if(power!=null){boolean compact=MeasureSpec.getSize(height)/getResources().getDisplayMetrics().density<600;height(status,compact?24:28);if(status instanceof android.view.ViewGroup){View label=((android.view.ViewGroup)status).getChildAt(0);height(label,compact?24:28);label.setPadding(px(12),px(2),px(12),px(2));}height(power,84);height(network,compact?48:56);height(stats,compact?56:68);if(location!=null){height(location,compact?20:26);location.setPadding(0,0,0,0);if(location instanceof android.widget.TextView){var label=(android.widget.TextView)location;label.setMaxLines(1);label.setEllipsize(android.text.TextUtils.TruncateAt.END);}}network.setPadding(px(14),px(compact?6:10),px(14),px(compact?6:10));for(int i=0;i<((LinearLayout)stats).getChildCount();i++){View card=((LinearLayout)stats).getChildAt(i);if(card instanceof LinearLayout)card.setPadding(px(14),px(compact?5:10),px(14),px(compact?5:10));}}super.onMeasure(width,height);}
}
