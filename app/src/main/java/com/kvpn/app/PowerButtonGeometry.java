package com.kvpn.app;
/** Visible capsule and pointer hit area stay identical in every connection state. */
public final class PowerButtonGeometry {
 private PowerButtonGeometry(){}
 public static float width(float available,float density){return Math.max(0,Math.min(240*density,available-24*density));}
 public static float height(float available,float width,float density){return Math.max(0,Math.min(Math.min(104*density,width*.44f),available-24*density));}
 public static boolean contains(float dx,float dy,float width,float height){
  if(width<=0||height<=0||Math.abs(dy)>height/2)return false;
  float radius=height/2,straight=Math.max(0,width/2-radius),x=Math.max(0,Math.abs(dx)-straight);
  return x*x+dy*dy<=radius*radius;
 }
}
