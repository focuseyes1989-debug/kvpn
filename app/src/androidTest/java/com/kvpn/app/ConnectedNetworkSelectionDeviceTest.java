package com.kvpn.app;

import android.app.Dialog;
import android.content.*;
import android.net.*;
import android.os.*;
import android.test.InstrumentationTestCase;
import android.view.*;

/** Uses existing user consent only; never grants VPN permission or accepts terms. */
@SuppressWarnings("deprecation")
public class ConnectedNetworkSelectionDeviceTest extends InstrumentationTestCase {
    private MainActivity activity;
    private VpnController vpn;
    private Context context;

    public void testConnectedPickerDisconnectsBeforeSelecting() throws Exception {
        context=getInstrumentation().getTargetContext();
        assertNull("Existing Android VPN approval required",VpnService.prepare(context));
        assertTrue("Existing WARP consent required",context.getSharedPreferences("settings",0).getBoolean("warp_terms_accepted",false));
        var monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);
        getInstrumentation().runOnMainSync(()->context.startActivity(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)));
        report("Waiting for the user to open K VPN");
        activity=(MainActivity)monitor.waitForActivityWithTimeout(120000);
        getInstrumentation().removeMonitor(monitor);
        assertNotNull("K VPN must be open in the foreground",activity);
        report("Foreground activity ready");
        vpn=((KApplication)context.getApplicationContext()).controller();
        String saved=vpn.store.load();
        var before=com.wireguard.config.Config.parse(new java.io.ByteArrayInputStream(ConfigTools.wireguardConfig(saved).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        try {
            vpn.disconnect();await(VpnController.Status.IDLE,20000);
            choose("Use 1.1.1.1 DNS only");
            connect();assertTrue(vpn.dnsMode());
            assertTrue("Encrypted DNS must actually verify",DnsOnlyProbe.verify(owned()));
            getInstrumentation().runOnMainSync(()->{
                try {Dialog dialog=open();assertTrue(dialog.isShowing());dialog.dismiss();}
                catch(Exception e){throw new RuntimeException(e);}
            });
            assertEquals("Browsing/cancelling chooser must keep the VPN connected",VpnController.Status.CONNECTED,vpn.status);
            report("DNS connected; opening/cancelling chooser preserved the connection");

            choose("Use WARP automatic location");awaitChoice(false);
            assertFalse("New WARP selection must be saved",vpn.freeMode());
            assertNull("Old DNS tunnel must be removed",owned());
            Thread.sleep(1500);assertEquals("Choosing must not auto-connect",VpnController.Status.IDLE,vpn.status);
            report("Connected DNS → WARP: disconnected, selected WARP, no automatic reconnect");

            connect();assertFalse(vpn.freeMode());
            String trace=trace(owned());assertTrue("WARP must verify",trace.contains("warp=on")||trace.contains("warp=plus"));
            choose("Use 1.1.1.1 DNS only");awaitChoice(true);
            assertTrue("New DNS selection must be saved",vpn.dnsMode());assertNull("Old WARP tunnel must be removed",owned());
            Thread.sleep(1500);assertEquals(VpnController.Status.IDLE,vpn.status);
            report("Connected WARP → DNS: disconnected, selected DNS, no automatic reconnect");
            var after=com.wireguard.config.Config.parse(new java.io.ByteArrayInputStream(ConfigTools.wireguardConfig(vpn.store.load()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            assertEquals("Personal profile identity must remain",before.getInterface().getKeyPair().getPrivateKey(),after.getInterface().getKeyPair().getPrivateKey());
            choose("Use WARP automatic location");
        } finally {vpn.disconnect();await(VpnController.Status.IDLE,25000);}
    }
    private void awaitChoice(boolean dns)throws Exception {
        long until=SystemClock.elapsedRealtime()+25000;
        while(SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==VpnController.Status.IDLE&&(dns?vpn.dnsMode():!vpn.freeMode()))return;Thread.sleep(250);}
        fail("Disconnect and network selection must both finish");
    }
    private void connect()throws Exception {
        getInstrumentation().runOnMainSync(()->{try{var method=MainActivity.class.getDeclaredMethod("startConnection");method.setAccessible(true);method.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}});
        await(VpnController.Status.CONNECTED,180000);
    }
    private void await(VpnController.Status wanted,long timeout)throws Exception {
        long until=SystemClock.elapsedRealtime()+timeout;
        while(SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==wanted)return;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);Thread.sleep(250);}
        assertEquals(vpn.message,wanted,vpn.status);
    }
    private Dialog open()throws Exception {
        var method=MainActivity.class.getDeclaredMethod("networkMenu");method.setAccessible(true);method.invoke(activity);
        var field=MainActivity.class.getDeclaredField("networkPicker");field.setAccessible(true);Dialog dialog=(Dialog)field.get(activity);assertNotNull(dialog);return dialog;
    }
    private void choose(String label)throws Exception {
        getInstrumentation().runOnMainSync(()->{try{Dialog dialog=open();View choice=find(dialog.getWindow().getDecorView(),label);assertNotNull(choice);assertTrue(choice.performClick());}catch(Exception e){throw new RuntimeException(e);}});
    }
    private View find(View view,String label){if(label.equals(view.getContentDescription()))return view;if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){View match=find(group.getChildAt(i),label);if(match!=null)return match;}return null;}
    private Network owned(){ConnectivityManager cm=(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);for(Network n:cm.getAllNetworks()){LinkProperties p=cm.getLinkProperties(n);if(p!=null)for(LinkAddress a:p.getLinkAddresses())if(a.getAddress().getHostAddress().equals("172.29.91.1"))return n;}return null;}
    private String trace(Network network)throws Exception {assertNotNull(network);var connection=(javax.net.ssl.HttpsURLConnection)network.openConnection(new java.net.URL("https://1.1.1.1/cdn-cgi/trace"),java.net.Proxy.NO_PROXY);connection.setConnectTimeout(12000);connection.setReadTimeout(12000);try(var in=connection.getInputStream()){return new String(Streams.read(in,8192),java.nio.charset.StandardCharsets.UTF_8);}finally{connection.disconnect();}}
    private void report(String message){Bundle result=new Bundle();result.putString("stream",message+"\n");getInstrumentation().sendStatus(0,result);}
}
