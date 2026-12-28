package com.kvpn.app;

/** Distances are dp. Vertical scroll, edge gestures and multiple fingers never switch pages. */
final class PageSwipeGesture {
 private float startX,startY;private int page;private boolean eligible,claimed,blocked;
 void begin(float x,float y,boolean allowed,int index){reset();startX=x;startY=y;page=index;eligible=allowed;}
 boolean claimed(){return claimed;}
 boolean move(float x,float y,int fingers,boolean cancelled){
  if(cancelled||fingers!=1){blocked=true;eligible=false;return claimed;}
  if(!eligible||blocked)return claimed;
  float dx=x-startX,dy=Math.abs(y-startY);
  if(!claimed&&dy>18&&dy>=Math.abs(dx)){eligible=false;return false;}
  int target=page+(dx<0?1:-1);
  if(!claimed&&Math.abs(dx)>=48&&Math.abs(dx)>dy*1.5f&&target>=0&&target<=3)claimed=true;
  return claimed;
 }
 int finish(float x,float y){int result=-1;float dx=x-startX;if(claimed&&!blocked&&Math.abs(dx)>=72&&Math.abs(dx)>Math.abs(y-startY)*1.5f){int next=page+(dx<0?1:-1);if(next>=0&&next<=3)result=next;}reset();return result;}
 void reset(){eligible=claimed=blocked=false;}
}
