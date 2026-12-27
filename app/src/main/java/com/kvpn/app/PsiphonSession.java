package com.kvpn.app;
import android.content.*;import android.os.*;import java.io.IOException;import java.util.function.BooleanSupplier;
/** Signature/UID-private bound connection to the separate Go runtime process. */
final class PsiphonSession implements AutoCloseable {
 private final Context context;private final boolean managed;private volatile Messenger remote;private volatile int port;private volatile boolean failed,closed;private boolean bound;
 private final Messenger replies=new Messenger(new Handler(Looper.getMainLooper()){@Override public void handleMessage(Message message){if(message.what==PsiphonProxyService.READY)port=message.arg1;else if(message.what==PsiphonProxyService.FAILED)failed=true;}});
 private final ServiceConnection connection=new ServiceConnection(){public void onServiceConnected(ComponentName name,IBinder service){remote=new Messenger(service);Message message=Message.obtain(null,PsiphonProxyService.START);message.replyTo=replies;message.arg1=managed?1:0;try{remote.send(message);}catch(RemoteException e){failed=true;}}public void onServiceDisconnected(ComponentName name){failed=true;}public void onNullBinding(ComponentName name){failed=true;}public void onBindingDied(ComponentName name){failed=true;}};
 PsiphonSession(Context context,boolean managed)throws IOException{this.context=context;this.managed=managed;bound=context.bindService(new Intent(context,PsiphonProxyService.class),connection,Context.BIND_AUTO_CREATE|Context.BIND_IMPORTANT);if(!bound)throw new IOException("Could not start private Psiphon service.");}
 int awaitPort(BooleanSupplier active)throws Exception{long until=SystemClock.elapsedRealtime()+45000;while(!closed&&active.getAsBoolean()&&SystemClock.elapsedRealtime()<until){if(failed)throw new IOException("Private Psiphon could not start. Check your imported profile and network.");if(port>0)return port;Thread.sleep(100);}throw new IOException("Private Psiphon did not respond. Check the server and try again.");}
 boolean failed(){return failed;}
 @Override public void close(){if(closed)return;closed=true;Messenger target=remote;if(target!=null)try{target.send(Message.obtain(null,PsiphonProxyService.STOP));}catch(RemoteException ignored){}if(bound){bound=false;try{context.unbindService(connection);}catch(IllegalArgumentException ignored){}}}
}
