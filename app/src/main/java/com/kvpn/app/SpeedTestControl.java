package com.kvpn.app;
import android.content.Context;import android.graphics.*;import android.view.*;import android.view.accessibility.AccessibilityNodeInfo;
/** One accessible start/stop/retry button. No idle animation or timer. */
final class SpeedTestControl extends View {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private boolean running,finished;private int progress;private final int ink,muted,accent;
 SpeedTestControl(Context c,int ink,int muted,int accent){super(c);this.ink=ink;this.muted=muted;this.accent=accent;setClickable(true);setFocusable(true);state(false,false,0);}
 void state(boolean running,boolean finished,int percent){this.running=running;this.finished=finished;progress=percent;setContentDescription(running?"Stop speed test":finished?"Run speed test again":"Start speed test");invalidate();}
 @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(info);info.setClassName("android.widget.Button");}
 @Override public void onDraw(Canvas canvas){super.onDraw(canvas);float d=getResources().getDisplayMetrics().density,cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy)-3*d;paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.8f*d);paint.setColor(muted);paint.setAlpha(80);canvas.drawCircle(cx,cy,r,paint);paint.setAlpha(255);paint.setColor(running?accent:ink);RectF oval=new RectF(cx-r,cy-r,cx+r,cy+r);
  if(running){paint.setStrokeWidth(2.5f*d);canvas.drawArc(oval,-90,Math.max(12,progress*3.6f),false,paint);paint.setStyle(Paint.Style.FILL);canvas.drawRoundRect(cx-7*d,cy-8*d,cx-2*d,cy+8*d,1*d,1*d,paint);canvas.drawRoundRect(cx+2*d,cy-8*d,cx+7*d,cy+8*d,1*d,1*d,paint);}
  else if(finished){paint.setStrokeWidth(2.5f*d);paint.setStrokeCap(Paint.Cap.ROUND);canvas.drawArc(new RectF(cx-9*d,cy-9*d,cx+9*d,cy+9*d),45,270,false,paint);float tipX=cx+6.364f*d,tipY=cy-6.364f*d;Path arrow=new Path();arrow.moveTo(tipX-6*d,tipY);arrow.lineTo(tipX,tipY);arrow.lineTo(tipX,tipY-6*d);canvas.drawPath(arrow,paint);paint.setStrokeCap(Paint.Cap.BUTT);}
  else{paint.setStyle(Paint.Style.FILL);Path triangle=new Path();triangle.moveTo(cx-5*d,cy-10*d);triangle.lineTo(cx+10*d,cy);triangle.lineTo(cx-5*d,cy+10*d);triangle.close();canvas.drawPath(triangle,paint);}
 }
 @Override public boolean performClick(){return super.performClick();}
}
