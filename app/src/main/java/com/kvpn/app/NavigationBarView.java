package com.kvpn.app;
import android.animation.ValueAnimator;import android.content.Context;import android.graphics.*;import android.os.SystemClock;import android.view.*;import android.view.animation.AccelerateDecelerateInterpolator;import android.widget.*;import android.content.res.ColorStateList;import java.util.function.Consumer;
/** A single moving selection pill; tab cells, icons and labels never change bounds. */
final class NavigationBarView extends LinearLayout {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final RectF pill=new RectF();private final Consumer<Float> progress;private final boolean dark;private float position;private int selected;private long deadline;private ValueAnimator movement;
 NavigationBarView(Context context,boolean dark,float position,int selected,long deadline,Consumer<Float> progress){super(context);this.dark=dark;this.position=position;this.selected=selected;this.deadline=deadline;this.progress=progress;setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setWillNotDraw(false);paint.setColor(dark?0x334f8fc9:0x225a91cc);}
 void select(int index,long finishAt){selected=index;deadline=finishAt;if(movement!=null){movement.cancel();movement=null;}int active=dark?0xff7db8ff:0xff245c93,muted=dark?0xffc3d2e0:0xff34485c;for(int i=0;i<getChildCount();i++){ViewGroup tab=(ViewGroup)getChildAt(i);boolean on=i==selected;tab.setSelected(on);String label=tab.getContentDescription().toString().split(",")[0];tab.setContentDescription(label+(on?", selected":""));((ImageView)tab.getChildAt(0)).setImageTintList(ColorStateList.valueOf(on?active:muted));((TextView)tab.getChildAt(1)).setTextColor(on?active:muted);}
  long remaining=deadline-SystemClock.uptimeMillis();if(!isAttachedToWindow()||!ValueAnimator.areAnimatorsEnabled()||remaining<=0||Math.abs(position-selected)<.001f){setPosition(selected);return;}
  movement=ValueAnimator.ofFloat(position,selected);movement.setDuration(remaining);movement.setInterpolator(new AccelerateDecelerateInterpolator());movement.addUpdateListener(a->setPosition((Float)a.getAnimatedValue()));movement.start();
 }
 private void setPosition(float value){position=value;progress.accept(value);invalidate();}
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();select(selected,deadline);}
 @Override protected void onDetachedFromWindow(){if(movement!=null){movement.cancel();movement=null;}super.onDetachedFromWindow();}
 @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);if(getChildCount()==0)return;float p=Math.max(0,Math.min(getChildCount()-1,position));int left=(int)Math.floor(p),right=Math.min(getChildCount()-1,left+1);float t=p-left;View a=getChildAt(left),b=getChildAt(right);pill.set(a.getLeft()+(b.getLeft()-a.getLeft())*t,getPaddingTop(),a.getRight()+(b.getRight()-a.getRight())*t,getHeight()-getPaddingBottom());float radius=16*getResources().getDisplayMetrics().density;canvas.drawRoundRect(pill,radius,radius,paint);}
}
