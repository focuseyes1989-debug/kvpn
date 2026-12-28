package com.kvpn.app;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.WindowManager;
import android.view.View;
import android.view.ViewGroup;
import android.content.Context;
import android.content.ContextWrapper;
import android.app.Activity;

/** Blurred wallpaper sampling, layered glass rims and native hotspot-following press light. */
final class SoftGlassDrawable extends Drawable {
    static final int SURFACE=0,INPUT=1,ACCENT=2,SELECTED=3;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF(),inner=new RectF();
    private final boolean dark;private final float radius,density;private final int kind;
    private Shader fill,edge,sheen,bevel;private int alpha=255;
    private Bitmap texture;private BitmapShader frost;private final Matrix mapping=new Matrix();private final int[] origin=new int[2],anchorOrigin=new int[2];
    SoftGlassDrawable(boolean dark,float density,int radius){this(dark,density,radius,SURFACE);}
    SoftGlassDrawable(boolean dark,float density,int radius,int kind){this.dark=dark;this.density=density;this.radius=radius*density;this.kind=kind;}
    @Override protected void onBoundsChange(Rect b){
        bounds.set(b);bounds.inset(.8f*density,.8f*density);inner.set(bounds);inner.inset(1.2f*density,1.2f*density);
        boolean accent=kind==ACCENT||kind==SELECTED;
        int[] colors=accent?(dark?new int[]{0xA34C91CE,0x8A20588F,0x92204474}:new int[]{0xC9F0FAFF,0xA3B9E2FF,0xA394C9F6}):kind==INPUT?(dark?new int[]{0x784E6172,0x5922374B}:new int[]{0x9CFFFFFF,0x6CE4F1FA}):(dark?new int[]{0x8A5D6D80,0x73374B60,0x8A263B50}:new int[]{0xA8FFFFFF,0x7AEDF6FD,0x8AD8EAF7});
        fill=new LinearGradient(b.left,b.top,b.right,Math.max(b.top+1,b.bottom),colors,null,Shader.TileMode.CLAMP);
        edge=new LinearGradient(b.left,b.top,b.right,Math.max(b.top+1,b.bottom),dark?new int[]{0xC2D7F0FF,0x24486A87,0x8AA3CAE9}:new int[]{0xFFFFFFFF,0x404C83AA,0xD9EDFAFF},new float[]{0,.6f,1},Shader.TileMode.CLAMP);
        sheen=new LinearGradient(0,b.top,0,Math.max(b.top+1,b.bottom),new int[]{0x20FFFFFF,0x00FFFFFF},new float[]{0,.45f},Shader.TileMode.CLAMP);
        bevel=new LinearGradient(b.left,b.top,b.right,Math.max(b.top+1,b.bottom),new int[]{0x88FFFFFF,0x00FFFFFF,0x50FFFFFF},new float[]{0,.5f,1},Shader.TileMode.CLAMP);
    }
    private static View backdrop(View view){if(view==null)return null;if(view.getBackground() instanceof NetworkBackdrop)return view;if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){View found=backdrop(group.getChildAt(i));if(found!=null)return found;}}return null;}
    private void sample(){
        Drawable.Callback callback=getCallback();for(int i=0;i<8&&callback instanceof Drawable;i++)callback=((Drawable)callback).getCallback();if(!(callback instanceof View))return;View owner=(View)callback,host=owner;
        while(!(host.getBackground() instanceof NetworkBackdrop)&&host.getParent() instanceof View)host=(View)host.getParent();
        if(!(host.getBackground() instanceof NetworkBackdrop)){
            Context context=owner.getContext();for(int i=0;i<8&&context instanceof ContextWrapper&&!(context instanceof Activity);i++)context=((ContextWrapper)context).getBaseContext();
            View found=context instanceof Activity?backdrop(((Activity)context).getWindow().getDecorView()):null;if(found!=null)host=found;
        }
        int w=host.getWidth(),h=host.getHeight();if(w<1||h<1)return;Bitmap next=SoftGlassTexture.blurred(dark,w,h);if(next!=texture){texture=next;frost=new BitmapShader(next,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);}
        owner.getLocationOnScreen(origin);host.getLocationOnScreen(anchorOrigin);mapping.setScale(w/(float)texture.getWidth(),h/(float)texture.getHeight());mapping.postTranslate(anchorOrigin[0]-origin[0],anchorOrigin[1]-origin[1]);frost.setLocalMatrix(mapping);
    }
    @Override public void draw(Canvas c){sample();paint.setAlpha(alpha);paint.setStyle(Paint.Style.FILL);if(frost!=null){paint.setShader(frost);c.drawRoundRect(bounds,radius,radius,paint);}paint.setShader(fill);c.drawRoundRect(bounds,radius,radius,paint);paint.setShader(sheen);c.drawRoundRect(inner,Math.max(0,radius-density),Math.max(0,radius-density),paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.25f*density);paint.setShader(edge);c.drawRoundRect(bounds,radius,radius,paint);paint.setStrokeWidth(density);paint.setShader(bevel);c.drawRoundRect(inner,Math.max(0,radius-density),Math.max(0,radius-density),paint);paint.setShader(null);}
    static Drawable create(boolean dark,float density,int radius,boolean clickable){return clickable?control(dark,density,radius,SURFACE):new SoftGlassDrawable(dark,density,radius);}
    static Drawable control(boolean dark,float density,int radius,int kind){return new RippleDrawable(ColorStateList.valueOf(dark?0x55D7F0FF:0x75FFFFFF),new SoftGlassDrawable(dark,density,radius,kind),null);}
    static Drawable field(boolean dark,float density,int radius){StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},new SoftGlassDrawable(dark,density,radius,SELECTED));d.addState(new int[]{},new SoftGlassDrawable(dark,density,radius,INPUT));return d;}
    static void dialog(AlertDialog d,boolean dark,float density){
        boolean wide=d.getContext().getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        if(d.getWindow()!=null){d.getWindow().setBackgroundDrawable(PageSurface.dialog(dark,density,wide?12:22));d.getWindow().setDimAmount(dark?.38f:.22f);d.getWindow().setLayout(Math.min((int)(400*density),d.getContext().getResources().getDisplayMetrics().widthPixels-(int)(32*density)),WindowManager.LayoutParams.WRAP_CONTENT);}
        android.widget.TextView message=d.findViewById(android.R.id.message);if(message!=null){message.setTextColor(dark?0xffc3d2e0:0xff34485c);message.setTextSize(14);message.setLineSpacing(3*density,1);}
        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){android.widget.Button button=d.getButton(which);if(button==null)continue;button.setAllCaps(false);button.setTextSize(13);button.setTextColor(dark?0xffedf6ff:0xff194f87);button.setBackgroundTintList(null);button.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(dark?0x267db8ff:0x182563eb),null,new android.graphics.drawable.ColorDrawable(Color.WHITE)));button.setStateListAnimator(null);button.setElevation(0);button.setPadding((int)(16*density),0,(int)(16*density),0);button.setMinHeight((int)(48*density));button.setMinimumHeight((int)(48*density));}
        if(d.getListView()!=null)d.getListView().setBackgroundColor(Color.TRANSPARENT);
    }
    @Override public void getOutline(Outline o){o.setRoundRect(getBounds(),radius);o.setAlpha(.18f);}
    @Override public void setAlpha(int n){alpha=n;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
