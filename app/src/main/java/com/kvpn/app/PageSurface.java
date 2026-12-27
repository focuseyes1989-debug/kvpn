package com.kvpn.app;
import android.content.res.ColorStateList;import android.graphics.drawable.*;
/** Shared restrained surfaces for pages and dialogs. */
final class PageSurface {
 static GradientDrawable card(boolean dark,float density,int radius){GradientDrawable d=new GradientDrawable();d.setColor(dark?0x66304056:0x88ffffff);d.setCornerRadius(radius*density);d.setStroke(Math.max(1,Math.round(density)),dark?0x304f6b89:0x65ffffff);return d;}
 static GradientDrawable dialog(boolean dark,float density,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,dark?new int[]{0xff193847,0xff292e50,0xff43334d}:new int[]{0xffd7f1f2,0xffe4e7f9,0xfff6e1ea});d.setCornerRadius(radius*density);d.setStroke(Math.max(1,Math.round(density)),dark?0x504f6b89:0x99ffffff);return d;}
 static android.graphics.drawable.Drawable action(boolean dark,float density){GradientDrawable fill=new GradientDrawable();fill.setColor(dark?0xff28577f:0xffd6e7fc);fill.setCornerRadius(14*density);fill.setStroke(Math.max(1,Math.round(density)),dark?0xff4679a3:0xffa7c5e8);return new RippleDrawable(ColorStateList.valueOf(0x337fc5ff),fill,null);}
}
