package com.kvpn.app;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Full-screen portrait VPN artwork, aspect-preserving and recorded once per viewport. */
final class NetworkBackdrop extends Drawable {
    private final boolean dark;private Picture picture;private int alpha=255;private final Paint layer=new Paint();
    private static java.lang.ref.WeakReference<Bitmap> wallpaper=new java.lang.ref.WeakReference<>(null);
    NetworkBackdrop(android.content.Context context,boolean dark,int surface){this.dark=dark;if(wallpaper.get()==null)wallpaper=new java.lang.ref.WeakReference<>(BitmapFactory.decodeResource(context.getResources(),R.drawable.vpn_phone_background));}
    @Override protected void onBoundsChange(Rect b){picture=new Picture();Canvas canvas=picture.beginRecording(Math.max(1,b.width()),Math.max(1,b.height()));drawWallpaper(canvas,Math.max(1,b.width()),Math.max(1,b.height()),dark);picture.endRecording();}
    static void drawWallpaper(Canvas canvas,int width,int height,boolean dark){
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG|Paint.DITHER_FLAG);Bitmap image=wallpaper.get();
        if(image!=null){float scale=Math.max(width/(float)image.getWidth(),height/(float)image.getHeight()),drawWidth=image.getWidth()*scale,drawHeight=image.getHeight()*scale;canvas.drawBitmap(image,null,new RectF((width-drawWidth)/2,(height-drawHeight)/2,(width+drawWidth)/2,(height+drawHeight)/2),paint);}
        else canvas.drawColor(0xff172b55);
        paint.setShader(new LinearGradient(0,0,0,height,dark?new int[]{0x1807101c,0x3807101c}:new int[]{0xc8ffffff,0xa8ffffff},null,Shader.TileMode.CLAMP));canvas.drawRect(0,0,width,height,paint);
    }
    @Override public void draw(Canvas canvas){if(picture==null)return;int save=canvas.save();canvas.translate(getBounds().left,getBounds().top);if(alpha<255){layer.setAlpha(alpha);int fade=canvas.saveLayer(0,0,getBounds().width(),getBounds().height(),layer);canvas.drawPicture(picture);canvas.restoreToCount(fade);}else canvas.drawPicture(picture);canvas.restoreToCount(save);}
    @Override public void setAlpha(int value){alpha=value;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
