package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
public final class PowerButtonGeometryTest {
 @Test public void capsuleFitsAvailableWidthAndShortLandscapeHeight(){assertEquals(240,PowerButtonGeometry.width(400,1),0);assertEquals(176,PowerButtonGeometry.width(200,1),0);assertEquals(56,PowerButtonGeometry.height(80,240,1),0);assertEquals(0,PowerButtonGeometry.width(10,1),0);}
 @Test public void touchAreaExcludesBlankSpaceAndRoundedCorners(){assertTrue(PowerButtonGeometry.contains(0,0,240,104));assertTrue(PowerButtonGeometry.contains(120,0,240,104));assertFalse(PowerButtonGeometry.contains(121,0,240,104));assertFalse(PowerButtonGeometry.contains(115,45,240,104));assertFalse(PowerButtonGeometry.contains(0,60,240,104));assertFalse(PowerButtonGeometry.contains(0,0,0,104));}
}
