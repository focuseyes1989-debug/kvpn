package com.kvpn.app;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

/** Static translucent glass: cached gradients and edge light, without a live blur pass. */
final class SoftGlassDrawable extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF surface=new RectF();
    private final boolean dark;private final float radius,density;
    private Shader fill,shine;private int alpha=255;
    SoftGlassDrawable(boolean dark,float density,int radius){this.dark=dark;this.density=density;this.radius=radius*density;}
    static Drawable create(boolean dark,float density,int radius,boolean clickable){
        Drawable glass=new SoftGlassDrawable(dark,density,radius);if(!clickable)return glass;
        GradientDrawable mask=new GradientDrawable();mask.setColor(Color.WHITE);mask.setCornerRadius(radius*density);
        return new RippleDrawable(ColorStateList.valueOf(dark?0x24FFFFFF:0x182563EB),glass,mask);
    }
    @Override protected void onBoundsChange(Rect bounds){
        surface.set(bounds);surface.inset(density*.65f,density*.65f);
        float h=Math.max(1,bounds.height()),w=Math.max(1,bounds.width());
        fill=new LinearGradient(bounds.left,bounds.top,bounds.left+w*.6f,bounds.top+h,
            dark?new int[]{0xD3354558,0xBB1B2B3E,0xC2162233}:new int[]{0xEDFFFFFF,0xBFFFFFFF,0xDBE9F2FA},new float[]{0,.52f,1},Shader.TileMode.CLAMP);
        shine=new LinearGradient(0,bounds.top,0,bounds.bottom,dark?new int[]{0x70FFFFFF,0x16FFFFFF,0x203F7593}:new int[]{0xFFFFFFFF,0x60FFFFFF,0x907D9BAF},new float[]{0,.42f,1},Shader.TileMode.CLAMP);
    }
    @Override public void draw(Canvas canvas){
        paint.setStyle(Paint.Style.FILL);paint.setShader(fill);paint.setAlpha(alpha);canvas.drawRoundRect(surface,radius,radius,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(density);paint.setShader(shine);canvas.drawRoundRect(surface,radius,radius,paint);paint.setShader(null);
    }
    @Override public void getOutline(Outline outline){outline.setRoundRect(getBounds(),radius);outline.setAlpha(dark?.18f:.12f);}
    @Override public void setAlpha(int value){alpha=value;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
