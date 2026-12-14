package com.kvpn.app;

import android.graphics.*;
import android.util.LruCache;

/** Only our generated wallpaper is sampled. Never captures app content or other windows. */
final class SoftGlassTexture {
    private static final LruCache<String,Bitmap> cache=new LruCache<>(4);
    static synchronized Bitmap blurred(boolean dark,int width,int height){
        String key=dark+":"+width+":"+height;Bitmap bitmap=cache.get(key);if(bitmap!=null)return bitmap;
        float scale=Math.min(1,480f/Math.max(width,height));int w=Math.max(1,Math.round(width*scale)),h=Math.max(1,Math.round(height*scale));
        bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);NetworkBackdrop.drawWallpaper(canvas,w,h,dark);
        int[] pixels=new int[w*h],scratch=new int[w*h];bitmap.getPixels(pixels,0,w,0,0,w,h);
        int radius=Math.max(3,Math.round(34*scale));
        for(int pass=0;pass<3;pass++){blur(pixels,scratch,w,h,radius,true);blur(scratch,pixels,w,h,radius,false);}
        bitmap.setPixels(pixels,0,w,0,0,w,h);cache.put(key,bitmap);return bitmap;
    }
    private static void blur(int[] from,int[] to,int w,int h,int radius,boolean horizontal){
        int lines=horizontal?h:w,length=horizontal?w:h,span=radius*2+1;
        for(int line=0;line<lines;line++){
            int r=0,g=0,b=0;
            for(int i=-radius;i<=radius;i++){int p=Math.max(0,Math.min(length-1,i)),color=from[horizontal?line*w+p:p*w+line];r+=(color>>16)&255;g+=(color>>8)&255;b+=color&255;}
            for(int p=0;p<length;p++){
                to[horizontal?line*w+p:p*w+line]=0xff000000|((r/span)<<16)|((g/span)<<8)|(b/span);
                int a=Math.max(0,p-radius),z=Math.min(length-1,p+radius+1);int old=from[horizontal?line*w+a:a*w+line],next=from[horizontal?line*w+z:z*w+line];
                r+=((next>>16)&255)-((old>>16)&255);g+=((next>>8)&255)-((old>>8)&255);b+=(next&255)-(old&255);
            }
        }
    }
}
