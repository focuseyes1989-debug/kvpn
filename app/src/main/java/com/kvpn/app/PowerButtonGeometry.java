package com.kvpn.app;

/** Shared visible circle and pointer hit area; independent of connection state. */
public final class PowerButtonGeometry {
    private PowerButtonGeometry() { }
    public static float radius(float width,float density){return Math.max(0,Math.min(92*density,width/2-2*density));}
    public static boolean contains(float dx,float dy,float radius){return radius>0 && dx*dx+dy*dy<=radius*radius;}
}
