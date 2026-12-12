package com.kvpn.app;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.lang.ref.WeakReference;

/** Decorative only: drawable backgrounds never participate in touch or accessibility. */
final class NetworkBackdrop extends Drawable {
 private static WeakReference<Bitmap> cached=new WeakReference<>(null);
 private final Bitmap globe;private final boolean dark;private final int surface;
 private final Paint image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),veil=new Paint();
 private int alpha=255;
 NetworkBackdrop(Context context,boolean dark,int surface){this.dark=dark;this.surface=surface;Bitmap bitmap=cached.get();if(bitmap==null){bitmap=BitmapFactory.decodeResource(context.getResources(),R.drawable.vpn_network_globe);cached=new WeakReference<>(bitmap);}globe=bitmap;}
 @Override public void draw(Canvas canvas){
  Rect bounds=getBounds();canvas.save();canvas.clipRect(bounds);canvas.drawColor(surface);
  float w=bounds.width(),h=bounds.height();if(w<=0||h<=0){canvas.restore();return;}boolean wide=w>h;float size=wide?h*1.45f:Math.max(w*1.6f,h*.65f),cx=bounds.left+w*(wide?.28f:.5f),cy=bounds.top+h*.52f;
  int layer=canvas.saveLayer(new RectF(bounds),null);image.setAlpha(Math.round(alpha*(dark?.26f:.22f)));if(globe!=null)canvas.drawBitmap(globe,null,new RectF(cx-size/2,cy-size/2,cx+size/2,cy+size/2),image);
  RadialGradient radial=new RadialGradient(0,0,1,new int[]{0xffffffff,0xebffffff,0x40ffffff,0x00ffffff},new float[]{0,.48f,.82f,1},Shader.TileMode.CLAMP);Matrix matrix=new Matrix();matrix.setScale(w*(wide?.47f:.65f),h*(wide?.63f:.5f));matrix.postTranslate(cx,cy);radial.setLocalMatrix(matrix);
  LinearGradient vertical=new LinearGradient(0,bounds.top,0,bounds.bottom,new int[]{0x00ffffff,0x60ffffff,0xffffffff,0x80ffffff,0x00ffffff},new float[]{0,.2f,.5f,.8f,1},Shader.TileMode.CLAMP);
  veil.setShader(new ComposeShader(radial,vertical,PorterDuff.Mode.DST_IN));veil.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));canvas.drawRect(bounds,veil);veil.setXfermode(null);canvas.restoreToCount(layer);canvas.restore();
 }
 @Override public void setAlpha(int alpha){this.alpha=alpha;invalidateSelf();}
 @Override public void setColorFilter(ColorFilter filter){image.setColorFilter(filter);invalidateSelf();}
 @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
