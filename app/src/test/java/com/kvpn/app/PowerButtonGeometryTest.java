package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
public final class PowerButtonGeometryTest {
    @Test public void radiusIsCappedAt92DpAcrossPhoneWidths(){assertEquals(92,PowerButtonGeometry.radius(320,1),0);assertEquals(276,PowerButtonGeometry.radius(1080,3),0);assertEquals(48,PowerButtonGeometry.radius(100,1),0);}
    @Test public void rejectsOutsideCircleIncludingBoundingBoxCorners(){assertTrue(PowerButtonGeometry.contains(0,0,92));assertTrue(PowerButtonGeometry.contains(92,0,92));assertFalse(PowerButtonGeometry.contains(93,0,92));assertFalse(PowerButtonGeometry.contains(90,90,92));assertFalse(PowerButtonGeometry.contains(0,0,0));}
}
