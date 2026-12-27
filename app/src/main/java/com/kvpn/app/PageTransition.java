package com.kvpn.app;
import android.animation.*;import android.app.Activity;import android.view.View;import android.view.ViewGroup;import android.view.animation.AccelerateDecelerateInterpolator;import java.util.function.Supplier;
/** Single-window horizontal slide-through with tab-order direction; navigation remains fixed. */
final class PageTransition {
 private boolean running,cancelling;private int direction=1;private View source,target;private ValueAnimator animator;
 boolean running(){return running;}
 void run(Activity owner,View from,Runnable change,Supplier<View> destination,Runnable ready,int direction){
  if(running)return;running=true;source=from;this.direction=direction<0?-1:1;
  Runnable replace=()->{try{change.run();target=destination.get();ready.run();if(source!=null&&source!=target){alpha(source,1);move(source,0);}if(target==null||owner.isFinishing()||owner.isDestroyed()||!ValueAnimator.areAnimatorsEnabled()){clear();return;}alpha(target,0);move(target,this.direction*40);animate(target,0,1,200,true,()->clear());}catch(RuntimeException failure){clear();throw failure;}};
  if(!ValueAnimator.areAnimatorsEnabled()||source==null||!source.isAttachedToWindow()){replace.run();return;}
  animate(source,1,0,80,false,replace);
 }
 private void animate(View view,float from,float to,long duration,boolean entering,Runnable completed){ValueAnimator next=ValueAnimator.ofFloat(from,to);animator=next;next.setDuration(duration);next.setInterpolator(new AccelerateDecelerateInterpolator());next.addUpdateListener(a->{float value=(Float)a.getAnimatedValue();alpha(view,value);move(view,direction*(entering?40f:-20f)*(1-value));});next.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){if(!cancelling){animator=null;completed.run();}}});next.start();}
 private void alpha(View page,float value){if(page instanceof ViewGroup){ViewGroup group=(ViewGroup)page;for(int i=0;i<group.getChildCount();i++){View child=group.getChildAt(i);if(!"main_navigation".equals(child.getTag()))child.setAlpha(value);}}else page.setAlpha(value);}
 private void move(View page,float offsetDp){float offset=offsetDp*page.getResources().getDisplayMetrics().density;if(page instanceof ViewGroup){ViewGroup group=(ViewGroup)page;for(int i=0;i<group.getChildCount();i++){View child=group.getChildAt(i);if(!"main_navigation".equals(child.getTag()))child.setTranslationX(offset);}}else page.setTranslationX(offset);}
 void cancel(){cancelling=true;if(animator!=null)animator.cancel();clear();cancelling=false;}
 private void clear(){if(source!=null){alpha(source,1);move(source,0);}if(target!=null){alpha(target,1);move(target,0);}source=target=null;animator=null;running=false;}
}
