package com.kvpn.app;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class PendingNetworkSelectionTest {
    @Test public void waitsForNativeTeardownAndCommitsOnlyOnce() {
        PendingNetworkSelection selection=new PendingNetworkSelection();
        List<String> events=new ArrayList<>();
        selection.choose(true,()->events.add("stop old tunnel"),()->events.add("save new network"));
        selection.complete(false); // CONNECTED/STOPPING IPC must not change settings.
        assertEquals(List.of("stop old tunnel"),events);
        selection.complete(true);
        selection.complete(true);
        assertEquals(List.of("stop old tunnel","save new network"),events);
    }
    @Test public void repeatedTapsCannotReplaceInFlightChoice() {
        PendingNetworkSelection selection=new PendingNetworkSelection();
        List<String> events=new ArrayList<>();
        selection.choose(true,()->events.add("stop"),()->events.add("Japan"));
        selection.choose(true,()->events.add("stop again"),()->events.add("Tor"));
        selection.complete(true);
        assertEquals(List.of("stop","Japan"),events);
    }
    @Test public void idleSelectionDoesNotStartOrStopAnyTunnel() {
        PendingNetworkSelection selection=new PendingNetworkSelection();
        List<String> events=new ArrayList<>();
        selection.choose(false,()->fail("No disconnect while idle"),()->events.add("WARP selected"));
        assertEquals(List.of("WARP selected"),events);
    }
    @Test public void teardownFailureOrDestroyedActivityDoesNotApplyChoice() {
        PendingNetworkSelection selection=new PendingNetworkSelection();
        selection.choose(true,()->{},()->fail("Activity was destroyed"));
        selection.clear();selection.complete(true);
        try { selection.choose(true,()->{throw new IllegalStateException();},()->fail("Stop failed"));fail(); }
        catch(IllegalStateException expected) {}
        selection.complete(true);
    }
}
