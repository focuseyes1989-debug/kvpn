package com.kvpn.app;
import android.test.InstrumentationTestCase;
import android.content.ComponentName;
import android.content.pm.*;
@SuppressWarnings("deprecation")
public final class NativeControlSecurityDeviceTest extends InstrumentationTestCase {
 public void testNativeControlIsPrivateAndIsolated()throws Exception{
  var c=getInstrumentation().getTargetContext();var pm=c.getPackageManager();PermissionInfo p=pm.getPermissionInfo(NativeVpnIpc.PERMISSION,0);assertEquals(PermissionInfo.PROTECTION_SIGNATURE,p.protectionLevel&PermissionInfo.PROTECTION_MASK_BASE);assertEquals(PackageManager.PERMISSION_GRANTED,pm.checkPermission(NativeVpnIpc.PERMISSION,c.getPackageName()));assertEquals(PackageManager.PERMISSION_DENIED,pm.checkPermission(NativeVpnIpc.PERMISSION,"com.android.shell"));ServiceInfo service=pm.getServiceInfo(new ComponentName(c,FreeVpnService.class),0);assertFalse(service.exported);assertTrue(service.processName.endsWith(":free"));assertEquals("android.permission.BIND_VPN_SERVICE",service.permission);
 }
}
