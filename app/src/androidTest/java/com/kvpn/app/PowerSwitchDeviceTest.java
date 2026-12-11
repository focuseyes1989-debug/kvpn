package com.kvpn.app;
import android.graphics.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.test.InstrumentationTestCase;
import java.io.*;
@SuppressWarnings("deprecation")
public final class PowerSwitchDeviceTest extends InstrumentationTestCase {
 public void testSwitchStatesAndTouchBounds()throws Exception{
  var context=getInstrumentation().getTargetContext();
  getInstrumentation().runOnMainSync(()->{
   float d=context.getResources().getDisplayMetrics().density;int width=Math.round(320*d),height=Math.round(180*d);
   for(boolean dark:new boolean[]{false,true}){
    Bitmap bitmap=Bitmap.createBitmap(width,height*3,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);canvas.drawColor(dark?0xFF0B1018:0xFFF5F7FA);
    Paint label=new Paint(Paint.ANTI_ALIAS_FLAG);label.setColor(dark?Color.WHITE:0xFF17212E);label.setTextSize(13*d);
    for(int state=0;state<3;state++){
     PowerView view=new PowerView(context);view.theme(dark);view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));view.layout(0,0,width,height);view.state(state==2,state==1);
     AccessibilityNodeInfo info=AccessibilityNodeInfo.obtain();view.onInitializeAccessibilityNodeInfo(info);assertTrue(info.isCheckable());assertEquals(state==2,info.isChecked());info.recycle();
     final int[] clicks={0};view.setOnClickListener(v->clicks[0]++);long time=android.os.SystemClock.uptimeMillis();
     MotionEvent down=MotionEvent.obtain(time,time,MotionEvent.ACTION_DOWN,2*d,2*d,0);assertFalse(view.onTouchEvent(down));down.recycle();assertEquals(0,clicks[0]);
     canvas.save();canvas.translate(0,state*height);canvas.drawText(state==0?"Disconnected":state==1?"Connecting":"Connected",12*d,21*d,label);view.draw(canvas);canvas.restore();
    }
    try(FileOutputStream out=new FileOutputStream(new File(context.getExternalFilesDir(null),dark?"switch-dark-preview.png":"switch-light-preview.png"))){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}catch(IOException error){throw new RuntimeException(error);}bitmap.recycle();
   }
  });
 }
}
