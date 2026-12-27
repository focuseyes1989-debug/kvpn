package com.kvpn.app;
import android.app.Service;import android.content.*;import android.net.VpnService;import android.os.*;import ca.psiphon.PsiphonTunnel;import java.util.concurrent.*;
/** Bound, non-exported :psiphon worker. It never establishes another Android TUN. */
public final class PsiphonProxyService extends VpnService {
 static final int START=1,STOP=2,READY=3,FAILED=4;private final ExecutorService worker=Executors.newSingleThreadExecutor();private volatile PsiphonTunnel tunnel;private volatile Messenger reply;private volatile boolean closed,connected;private volatile int port;
 private final Messenger binder=new Messenger(new Handler(Looper.getMainLooper()){@Override public void handleMessage(Message message){if(message.what==START){reply=message.replyTo;worker.execute(()->startTunnel());}else if(message.what==STOP)closeTunnel();}});
 @Override public IBinder onBind(Intent intent){return binder.getBinder();}
 private void startTunnel(){try{PsiphonProfile profile=PsiphonProfile.parse(new ProfileStore(this,"psiphon_private").load());java.io.File folder=new java.io.File(getNoBackupFilesDir(),"psiphon-core");if(!folder.isDirectory()&&!folder.mkdirs())throw new java.io.IOException("Cannot prepare private storage");String config=profile.config(folder.getAbsolutePath());
  PsiphonTunnel current=PsiphonTunnel.newPsiphonTunnel(new PsiphonTunnel.HostService(){public Context getContext(){return PsiphonProxyService.this;}public String getPsiphonConfig(){return config;}public void onDiagnosticMessage(String ignored){}public void bindToDevice(long fd)throws PsiphonTunnel.Exception{if(fd<0||fd>Integer.MAX_VALUE||!protect((int)fd))throw new PsiphonTunnel.Exception("Could not protect private transport socket");}public void onListeningSocksProxyPort(int value){port=value;publishReady();}public void onConnected(){connected=true;publishReady();}public void onConnecting(){connected=false;}public void onExiting(){if(!closed)publish(FAILED,0);}});
  tunnel=current;if(closed){current.stop();return;}current.setVpnMode(true);current.startTunneling("");
 }catch(Exception|LinkageError failure){if(!closed)publish(FAILED,0);}}
 private void publishReady(){if(connected&&port>0&&!closed)publish(READY,port);}
 private void publish(int what,int value){Messenger target=reply;if(target==null)return;Message message=Message.obtain(null,what);message.arg1=value;try{target.send(message);}catch(RemoteException ignored){}}
 private void closeTunnel(){if(closed)return;closed=true;worker.execute(()->{PsiphonTunnel current=tunnel;tunnel=null;if(current!=null)current.stop();});}
 @Override public void onDestroy(){closeTunnel();worker.shutdown();super.onDestroy();}
}
