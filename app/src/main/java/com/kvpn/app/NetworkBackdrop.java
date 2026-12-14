package com.kvpn.app;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Icon-matched multicolor glass wallpaper, recorded once when the viewport changes. */
final class NetworkBackdrop extends Drawable {
    private final boolean dark;private Picture picture;private int alpha=255;private final Paint layer=new Paint();
    private static Drawable.ConstantState iconPalette;
    private static java.lang.ref.WeakReference<Bitmap> globe=new java.lang.ref.WeakReference<>(null);
    NetworkBackdrop(android.content.Context context,boolean dark,int surface){this.dark=dark;if(iconPalette==null){Drawable palette=context.getDrawable(R.drawable.ic_launcher_background);if(palette!=null)iconPalette=palette.getConstantState();}if(globe.get()==null)globe=new java.lang.ref.WeakReference<>(BitmapFactory.decodeResource(context.getResources(),R.drawable.vpn_network_globe));}
    @Override protected void onBoundsChange(Rect b){picture=new Picture();Canvas c=picture.beginRecording(Math.max(1,b.width()),Math.max(1,b.height()));drawWallpaper(c,Math.max(1,b.width()),Math.max(1,b.height()),dark);picture.endRecording();}
    static void drawWallpaper(Canvas canvas,int width,int height,boolean dark){
        int save=canvas.save();canvas.scale(width/400f,height/840f);Paint p=new Paint(3);
        // Use the launcher's actual vector palette, without the K foreground or the old blue wave.
        if(iconPalette!=null){Drawable palette=iconPalette.newDrawable();palette.setBounds(0,0,400,840);palette.draw(canvas);}
        else{p.setShader(new LinearGradient(0,0,400,840,new int[]{0xff087EBC,0xff3452E8,0xff8B37DD,0xffE43E8B},new float[]{0,.4f,.73f,1},Shader.TileMode.CLAMP));canvas.drawRect(0,0,400,840,p);}
        p.setShader(null);p.setColor(dark?0xB20B1018:0xA8FFFFFF);canvas.drawRect(0,0,400,840,p);
        Bitmap network=globe.get();if(network!=null){
            int content=canvas.saveLayer(0,0,400,840,null);p.setShader(null);p.setColor(Color.WHITE);p.setAlpha(dark?58:48);p.setFilterBitmap(true);canvas.drawBitmap(network,null,new RectF(-155,90,555,800),p);p.setAlpha(255);
            p.setShader(new RadialGradient(200,445,360,new int[]{0xffffffff,0x9cffffff,0x00ffffff},new float[]{0,.6f,1},Shader.TileMode.CLAMP));p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));canvas.drawRect(0,0,400,840,p);p.setXfermode(null);canvas.restoreToCount(content);
        }canvas.restoreToCount(save);
    }
    @Override public void draw(Canvas c){if(picture==null)return;int save=c.save();c.translate(getBounds().left,getBounds().top);if(alpha<255){layer.setAlpha(alpha);int l=c.saveLayer(0,0,getBounds().width(),getBounds().height(),layer);c.drawPicture(picture);c.restoreToCount(l);}else c.drawPicture(picture);c.restoreToCount(save);}
    @Override public void setAlpha(int value){alpha=value;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
