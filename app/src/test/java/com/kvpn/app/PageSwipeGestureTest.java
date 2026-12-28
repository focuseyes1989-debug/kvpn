package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class PageSwipeGestureTest {
 @Test public void adjacentPagesAndBoundaries(){for(int page=0;page<4;page++){for(int direction:new int[]{-1,1}){PageSwipeGesture g=new PageSwipeGesture();g.begin(200,100,true,page);int target=page+(direction<0?1:-1);boolean valid=target>=0&&target<4;assertEquals(valid,g.move(200+direction*100,105,1,false));assertEquals(valid?target:-1,g.finish(200+direction*100,105));}}}
 @Test public void verticalScrollNeverBecomesSwipe(){PageSwipeGesture g=new PageSwipeGesture();g.begin(200,100,true,1);assertFalse(g.move(205,135,1,false));assertFalse(g.move(70,140,1,false));assertEquals(-1,g.finish(70,140));}
 @Test public void shortDragAndProtectedControlsDoNotNavigate(){PageSwipeGesture g=new PageSwipeGesture();g.begin(200,100,true,1);assertTrue(g.move(145,100,1,false));assertEquals(-1,g.finish(145,100));g.begin(200,100,false,1);assertFalse(g.move(40,100,1,false));assertEquals(-1,g.finish(40,100));}
 @Test public void multipleFingersAndCancelDoNotNavigate(){PageSwipeGesture g=new PageSwipeGesture();g.begin(200,100,true,1);assertTrue(g.move(140,100,1,false));assertTrue(g.move(100,100,2,false));assertEquals(-1,g.finish(70,100));g.begin(200,100,true,1);assertTrue(g.move(100,100,1,false));g.move(80,100,1,true);assertEquals(-1,g.finish(50,100));}
}
