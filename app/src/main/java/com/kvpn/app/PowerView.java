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
 private boolean connected,busy,dark,compact;private float position;
 private ValueAnimator movement;
 private android.graphics.drawable.Drawable trackGlass;
 private Shader glass,edge,thumb;private int glassKey=-1;private float glassWidth,glassHeight;private final Matrix thumbMatrix=new Matrix();
 public PowerView(Context context){super(context);setLayerType(View.LAYER_TYPE_SOFTWARE,null);setFocusable(true);setClickable(true);}
 public void compact(boolean value){compact=value;invalidate();}
 public void theme(boolean value){dark=value;trackGlass=SoftGlassDrawable.create(dark,getResources().getDisplayMetrics().density,999,true);trackGlass.setCallback(this);invalidate();}
 public void state(boolean up,boolean waiting){
  boolean changed=connected!=up||busy!=waiting;connected=up;busy=waiting;
  setContentDescription(waiting?"Connecting. Tap to cancel":up?"Disconnect VPN":"Connect VPN");
  if(changed){if(movement!=null)movement.cancel();float target=up&&!waiting?1f:0f;
   if(isAttachedToWindow()&&isShown()){movement=ValueAnimator.ofFloat(position,target);movement.setDuration(200);movement.addUpdateListener(a->{position=(float)a.getAnimatedValue();invalidate();});movement.start();}else position=target;
   sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
  }invalidate();
 }
 private void bounds(){float density=getResources().getDisplayMetrics().density;float width=PowerButtonGeometry.width(getWidth(),density),height=PowerButtonGeometry.height(getHeight(),width,density);if(compact){width=Math.min(width,176*density);height=Math.max(0,Math.min(68*density,Math.min(width*.4f,getHeight()-16*density)));}track.set((getWidth()-width)/2,(getHeight()-height)/2,(getWidth()+width)/2,(getHeight()+height)/2);}
 boolean containsTouch(float x,float y){return inside(x,y);}
 private boolean inside(float x,float y){bounds();return PowerButtonGeometry.contains(x-getWidth()/2f,y-getHeight()/2f,track.width(),track.height());}
 @Override public boolean onTouchEvent(MotionEvent event){
  if(event.getActionMasked()==MotionEvent.ACTION_DOWN&&!inside(event.getX(),event.getY()))return false;
  if((event.getActionMasked()==MotionEvent.ACTION_MOVE||event.getActionMasked()==MotionEvent.ACTION_UP)&&!inside(event.getX(),event.getY())){MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);super.onTouchEvent(cancel);cancel.recycle();return true;}
  return super.onTouchEvent(event);
 }
 @Override protected boolean verifyDrawable(android.graphics.drawable.Drawable d){return d==trackGlass||super.verifyDrawable(d);}
 @Override protected void drawableStateChanged(){super.drawableStateChanged();if(trackGlass!=null)trackGlass.setState(getDrawableState());}
 @Override public void drawableHotspotChanged(float x,float y){super.drawableHotspotChanged(x,y);if(trackGlass!=null)trackGlass.setHotspot(x,y);}
 @Override public boolean performClick(){return super.performClick();}
 @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(info);info.setClassName("android.widget.Switch");info.setCheckable(true);info.setChecked(connected&&!busy);if(android.os.Build.VERSION.SDK_INT>=30)info.setStateDescription(busy?"Connecting":connected?"Connected":"Disconnected");}
 @Override protected void onDetachedFromWindow(){if(movement!=null)movement.cancel();position=connected&&!busy?1f:0f;super.onDetachedFromWindow();}
 @Override protected void onDraw(Canvas canvas){
  super.onDraw(canvas);bounds();if(track.height()<=0)return;
  float d=getResources().getDisplayMetrics().density,r=track.height()/2;
  int accent=busy?(dark?0xFF7DB8FF:0xFF2563EB):connected?(dark?0xFF39E58C:0xFF087A45):(dark?0xFFFFA0A8:0xFFB54752);
  int key=(dark?4:0)+(busy?2:connected?1:0);
  if(key!=glassKey||glassWidth!=track.width()||glassHeight!=track.height()){
   glassKey=key;glassWidth=track.width();glassHeight=track.height();
   int tint=busy?(dark?0x44386188:0x446CAFF0):connected?(dark?0x442E745A:0x4483D7AE):(dark?0x4463424F:0x44EFABB6);
   glass=new LinearGradient(0,0,track.width()*.65f,track.height(),new int[]{dark?0x18526174:0x28FFFFFF,tint,dark?0x24223445:0x20E4EDF4},new float[]{0,.52f,1},Shader.TileMode.CLAMP);
   edge=new LinearGradient(0,0,0,track.height(),new int[]{dark?0xB5FFFFFF:0xFFFFFFFF,(accent&0x00FFFFFF)|0x65000000,dark?0x204D7085:0x80FFFFFF},new float[]{0,.55f,1},Shader.TileMode.CLAMP);
   thumb=new RadialGradient(-.25f,-.4f,1.5f,dark?new int[]{0xFFFFFFFF,0xE4DFEAF3,0xB89CB4C9}:new int[]{0xFFFFFFFF,0xF0FFFFFF,0xD1C5D7E5},new float[]{0,.6f,1},Shader.TileMode.CLAMP);
  }
  if(trackGlass==null)theme(dark);trackGlass.setBounds(Math.round(track.left),Math.round(track.top),Math.round(track.right),Math.round(track.bottom));trackGlass.draw(canvas);
  canvas.save();canvas.translate(track.left,track.top);
  arc.set(0,0,track.width(),track.height());paint.setStyle(Paint.Style.FILL);paint.setColor(dark?0x55233647:0x253D596D);paint.setShadowLayer(9*d,0,4*d,dark?0x50000000:0x203B566D);canvas.drawRoundRect(arc,r,r,paint);paint.clearShadowLayer();
  paint.setAlpha(255);paint.setShader(glass);canvas.drawRoundRect(arc,r,r,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.2f*d);paint.setShader(edge);canvas.drawRoundRect(arc,r,r,paint);paint.setShader(null);canvas.restore();
  float thumbRadius=r-7*d,cx=track.left+r+(track.width()-2*r)*position,cy=track.centerY();
  paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);paint.setShadowLayer(7*d,0,3*d,dark?0x55000000:0x28445D72);canvas.drawCircle(cx,cy,thumbRadius,paint);paint.clearShadowLayer();
  thumbMatrix.setScale(thumbRadius,thumbRadius);thumbMatrix.postTranslate(cx,cy);thumb.setLocalMatrix(thumbMatrix);paint.setShader(thumb);canvas.drawCircle(cx,cy,thumbRadius,paint);paint.setShader(null);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(d);paint.setColor(0xDAFFFFFF);canvas.drawCircle(cx,cy,thumbRadius-d*.5f,paint);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeWidth(3*d);paint.setColor(busy?0xFF2563EB:connected?0xFF087A45:0xFF8D626B);
  float symbol=thumbRadius*.38f;
  if(busy){arc.set(cx-symbol,cy-symbol,cx+symbol,cy+symbol);paint.setColor(0xFFD7E4F8);canvas.drawOval(arc,paint);paint.setColor(0xFF2563EB);canvas.drawArc(arc,(SystemClock.uptimeMillis()%1200)*.3f,105,false,paint);if(isShown()&&getWindowVisibility()==VISIBLE)postInvalidateOnAnimation();}
  else if(connected){canvas.drawLine(cx-symbol*.65f,cy,cx-symbol*.15f,cy+symbol*.5f,paint);canvas.drawLine(cx-symbol*.15f,cy+symbol*.5f,cx+symbol*.75f,cy-symbol*.6f,paint);}
  else{arc.set(cx-symbol,cy-symbol,cx+symbol,cy+symbol);canvas.drawArc(arc,-48,276,false,paint);canvas.drawLine(cx,cy-symbol*1.15f,cx,cy-symbol*.15f,paint);}
 }
}
