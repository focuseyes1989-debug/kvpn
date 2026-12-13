package com.kvpn.app;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;

/** Large pill switch with a moving thumb; only a verified connection is shown as on. */
public final class PowerView extends View {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final RectF track=new RectF(),arc=new RectF();
 private boolean connected,busy,dark;private float position;
 private ValueAnimator movement;
 public PowerView(Context context){super(context);setLayerType(View.LAYER_TYPE_SOFTWARE,null);setFocusable(true);setClickable(true);}
 public void theme(boolean value){dark=value;invalidate();}
 public void state(boolean up,boolean waiting){
  boolean changed=connected!=up||busy!=waiting;connected=up;busy=waiting;
  setContentDescription(waiting?"Connecting. Tap to cancel":up?"Disconnect VPN":"Connect VPN");
  if(changed){if(movement!=null)movement.cancel();float target=waiting?.5f:up?1f:0f;
   if(isAttachedToWindow()&&isShown()){movement=ValueAnimator.ofFloat(position,target);movement.setDuration(200);movement.addUpdateListener(a->{position=(float)a.getAnimatedValue();invalidate();});movement.start();}else position=target;
   sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
  }invalidate();
 }
 private void bounds(){float density=getResources().getDisplayMetrics().density;float width=PowerButtonGeometry.width(getWidth(),density),height=PowerButtonGeometry.height(getHeight(),width,density);track.set((getWidth()-width)/2,(getHeight()-height)/2,(getWidth()+width)/2,(getHeight()+height)/2);}
 private boolean inside(float x,float y){bounds();return PowerButtonGeometry.contains(x-getWidth()/2f,y-getHeight()/2f,track.width(),track.height());}
 @Override public boolean onTouchEvent(MotionEvent event){
  if(event.getActionMasked()==MotionEvent.ACTION_DOWN&&!inside(event.getX(),event.getY()))return false;
  if((event.getActionMasked()==MotionEvent.ACTION_MOVE||event.getActionMasked()==MotionEvent.ACTION_UP)&&!inside(event.getX(),event.getY())){MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);super.onTouchEvent(cancel);cancel.recycle();return true;}
  return super.onTouchEvent(event);
 }
 @Override public boolean performClick(){return super.performClick();}
 @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(info);info.setClassName("android.widget.Switch");info.setCheckable(true);info.setChecked(connected&&!busy);if(android.os.Build.VERSION.SDK_INT>=30)info.setStateDescription(busy?"Connecting":connected?"Connected":"Disconnected");}
 @Override protected void onDetachedFromWindow(){if(movement!=null)movement.cancel();position=busy?.5f:connected?1f:0f;super.onDetachedFromWindow();}
 @Override protected void onDraw(Canvas canvas){
  super.onDraw(canvas);bounds();if(track.height()<=0)return;
  float d=getResources().getDisplayMetrics().density,r=track.height()/2;
  int accent=busy?(dark?0xFF7DB8FF:0xFF2563EB):connected?(dark?0xFF39E58C:0xFF087A45):(dark?0xFFFFA0A8:0xFFB54752);
  int fill=busy?(dark?0xFF17344F:0xFFDCEAFF):connected?(dark?0xFF177745:0xFF21B86B):(dark?0xFF3B2932:0xFFF5E5E9);
  paint.setStyle(Paint.Style.FILL);paint.setColor(fill);canvas.drawRoundRect(track,r,r,paint);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f*d);paint.setColor(connected?(dark?0xFF26995F:0xFF139951):accent);paint.setAlpha(connected?255:110);canvas.drawRoundRect(track,r,r,paint);paint.setAlpha(255);
  float thumbRadius=r-7*d,cx=track.left+r+(track.width()-2*r)*position,cy=track.centerY();
  paint.setStyle(Paint.Style.FILL);paint.setColor(dark?0xFFF1F5F9:Color.WHITE);paint.setShadowLayer(5*d,0,2*d,dark?0x66000000:0x30314050);canvas.drawCircle(cx,cy,thumbRadius,paint);paint.clearShadowLayer();
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeWidth(3*d);paint.setColor(busy?0xFF2563EB:connected?0xFF087A45:0xFF8D626B);
  float symbol=thumbRadius*.38f;
  if(busy){arc.set(cx-symbol,cy-symbol,cx+symbol,cy+symbol);paint.setColor(0xFFD7E4F8);canvas.drawOval(arc,paint);paint.setColor(0xFF2563EB);canvas.drawArc(arc,(SystemClock.uptimeMillis()%1200)*.3f,105,false,paint);if(isShown()&&getWindowVisibility()==VISIBLE)postInvalidateOnAnimation();}
  else if(connected){canvas.drawLine(cx-symbol*.65f,cy,cx-symbol*.15f,cy+symbol*.5f,paint);canvas.drawLine(cx-symbol*.15f,cy+symbol*.5f,cx+symbol*.75f,cy-symbol*.6f,paint);}
  else{arc.set(cx-symbol,cy-symbol,cx+symbol,cy+symbol);canvas.drawArc(arc,-48,276,false,paint);canvas.drawLine(cx,cy-symbol*1.15f,cx,cy-symbol*.15f,paint);}
 }
}
