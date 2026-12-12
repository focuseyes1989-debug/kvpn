package com.kvpn.app;
import android.test.InstrumentationTestCase;
import android.app.Dialog;
import android.content.Intent;
import android.view.*;
import android.widget.*;
import android.os.SystemClock;
import java.util.concurrent.atomic.AtomicInteger;

/** A real touch must reach ListView selection, including the ms side of a row. */
public final class NetworkRowDeviceTest extends InstrumentationTestCase {
 public void testLatencyRowSelectsFromNameAndMs()throws Exception{
  var context=getInstrumentation().getTargetContext();var activity=(MainActivity)getInstrumentation().startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  Dialog[] dialog={null};ListView[] list={null};AtomicInteger clicked=new AtomicInteger();
  try{getInstrumentation().runOnMainSync(()->{try{
   var factory=MainActivity.class.getDeclaredMethod("qualityRow",String.class,Long.class);factory.setAccessible(true);
   list[0]=new ListView(activity);list[0].setAdapter(new BaseAdapter(){public int getCount(){return 1;}public Object getItem(int p){return "SG";}public long getItemId(int p){return p;}public View getView(int p,View recycled,ViewGroup parent){try{return (View)factory.invoke(activity,"Singapore",Long.valueOf(42));}catch(Exception e){throw new RuntimeException(e);}}});
   list[0].setOnItemClickListener((parent,view,position,id)->clicked.incrementAndGet());dialog[0]=new Dialog(activity);dialog[0].setContentView(list[0]);dialog[0].show();dialog[0].getWindow().setLayout(-1,(int)(180*activity.getResources().getDisplayMetrics().density));
  }catch(Exception e){throw new RuntimeException(e);}});getInstrumentation().waitForIdleSync();
   int[] point=new int[4];getInstrumentation().runOnMainSync(()->{View row=list[0].getChildAt(0);row.getLocationOnScreen(point);point[2]=row.getWidth();point[3]=row.getHeight();});
   tap(point[0]+point[2]*.2f,point[1]+point[3]/2f);awaitClick(clicked,1);assertEquals("Name tap must select the latency row",1,clicked.get());
   tap(point[0]+point[2]*.9f,point[1]+point[3]/2f);awaitClick(clicked,2);assertEquals("ms tap must select the same row",2,clicked.get());
  }finally{getInstrumentation().runOnMainSync(()->{if(dialog[0]!=null)dialog[0].dismiss();});}
 }
 private void awaitClick(AtomicInteger clicked,int expected)throws Exception{long end=SystemClock.uptimeMillis()+2000;while(clicked.get()<expected&&SystemClock.uptimeMillis()<end){getInstrumentation().waitForIdleSync();Thread.sleep(20);}}
 private void tap(float x,float y){long at=SystemClock.uptimeMillis();MotionEvent down=MotionEvent.obtain(at,at,MotionEvent.ACTION_DOWN,x,y,0);try{getInstrumentation().sendPointerSync(down);SystemClock.sleep(80);MotionEvent up=MotionEvent.obtain(at,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,x,y,0);try{getInstrumentation().sendPointerSync(up);}finally{up.recycle();}}finally{down.recycle();}}
}
