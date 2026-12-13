package com.kvpn.app;
import org.junit.Test;
import java.util.HashSet;
import static org.junit.Assert.*;
public final class WarpRoutePolicyTest {
 @Test public void port500PrecedesOtherPortsWithoutLosingSavedRoute(){
  var routes=WarpRoutePolicy.candidates("188.114.98.205:4500",true);
  assertEquals("188.114.98.205:500",routes.get(0));
  assertEquals("188.114.98.1:500",routes.get(1));
  boolean fallback=false;for(String route:routes){assertTrue(ConfigTools.validEndpoint(route));if(!route.endsWith(":500"))fallback=true;else assertFalse(fallback);}
  assertTrue(routes.contains("188.114.98.205:4500"));assertTrue(routes.contains("162.159.195.88:2408"));
  assertEquals(routes.size(),new HashSet<>(routes).size());
 }
 @Test public void manualEndpointIsNeverRewritten(){assertEquals(java.util.List.of("[2606:4700::1]:2408"),WarpRoutePolicy.candidates("[2606:4700::1]:2408",false));}
 @Test public void invalidSavedEndpointCannotEnterPlan(){var routes=WarpRoutePolicy.candidates("bad:0",true);assertEquals("188.114.98.1:500",routes.get(0));assertTrue(WarpRoutePolicy.candidates("bad:0",false).isEmpty());}
 @Test public void budgetsAreClampedAtDeadline(){assertEquals(4000,WarpRoutePolicy.remaining(10000,1000,4000));assertEquals(500,WarpRoutePolicy.remaining(10000,9500,4000));assertEquals(0,WarpRoutePolicy.remaining(10000,10001,4000));}
}
