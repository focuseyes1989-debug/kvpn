package com.kvpn.app;

import android.app.*;import android.content.*;import android.graphics.Color;import android.net.*;import android.view.*;import android.widget.*;
import java.io.*;import java.util.Locale;import java.util.concurrent.*;import java.util.function.BooleanSupplier;

/** Foreground-only UI: dismissing, pausing or changing connection cancels the test. */
final class SpeedTestDialog implements AutoCloseable {
 private final Activity activity;private final VpnController vpn;private final Dialog dialog;
 private final TextView path,status,latency,download,upload,usage;private final SpeedTestControl control;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();private InternetSpeedTest test;private boolean running,closed;private int generation,lastProgress;
 SpeedTestDialog(Activity activity,VpnController vpn){this(activity,vpn,activity.getSharedPreferences("settings",0).getBoolean("dark_theme",false));}
 SpeedTestDialog(Activity activity,VpnController vpn,boolean dark){
  this.activity=activity;this.vpn=vpn;int ink=dark?0xFFF4F6F8:0xFF17212E,muted=dark?0xFFC3D2E0:0xFF34485C,accent=dark?0xFF7DB8FF:0xFF2563EB;
  LinearLayout body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(22),dp(10),dp(22),dp(16));boolean wide=activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;body.setBackground(PageSurface.dialog(dark,activity.getResources().getDisplayMetrics().density,wide?12:22));
  LinearLayout heading=new LinearLayout(activity);heading.setGravity(Gravity.CENTER_VERTICAL);TextView title=text("Speed test",18,ink);heading.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));TextView close=text("×",27,muted);close.setGravity(Gravity.CENTER);close.setContentDescription("Close speed test");heading.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));body.addView(heading);
  LinearLayout hero=new LinearLayout(activity);hero.setGravity(Gravity.CENTER_VERTICAL);download=text("—",96,ink);download.setTypeface(android.graphics.Typeface.create("sans-serif-light",android.graphics.Typeface.NORMAL));download.setGravity(Gravity.CENTER);download.setSingleLine(true);download.setAutoSizeTextTypeUniformWithConfiguration(40,104,2,android.util.TypedValue.COMPLEX_UNIT_SP);hero.addView(download,new LinearLayout.LayoutParams(0,dp(150),1));
  LinearLayout unit=new LinearLayout(activity);unit.setOrientation(LinearLayout.VERTICAL);unit.setGravity(Gravity.CENTER);TextView mbps=text("Mbps",23,muted);mbps.setGravity(Gravity.CENTER);unit.addView(mbps);control=new SpeedTestControl(activity,ink,muted,accent);LinearLayout.LayoutParams buttonSize=new LinearLayout.LayoutParams(dp(54),dp(54));buttonSize.topMargin=dp(14);unit.addView(control,buttonSize);hero.addView(unit,new LinearLayout.LayoutParams(dp(78),-2));body.addView(hero);
  status=line(body,"",13,muted);status.setGravity(Gravity.CENTER);status.setVisibility(View.GONE);
  LinearLayout details=new LinearLayout(activity);details.setOrientation(LinearLayout.VERTICAL);details.setVisibility(View.GONE);details.setPadding(dp(14),dp(10),dp(14),dp(10));details.setBackground(PageSurface.card(dark,activity.getResources().getDisplayMetrics().density,wide?12:22));
  path=line(details,"Connection",12,muted);
  latency=metric(details,"HTTPS latency","— ms",ink,muted);upload=metric(details,"Upload","— Mbps",ink,muted);usage=line(details,"Transferred: 0 B",12,muted);line(details,"Quick estimate to Cloudflare, not maximum ISP speed. HTTPS latency includes connection and server time.",11,muted);
  LinearLayout toggle=new LinearLayout(activity);toggle.setGravity(Gravity.CENTER);toggle.setMinimumHeight(dp(48));TextView more=text("More details",13,muted);toggle.addView(more);ImageView arrow=new ImageView(activity);arrow.setImageResource(R.drawable.ic_speed_chevron);arrow.setImageTintList(android.content.res.ColorStateList.valueOf(muted));LinearLayout.LayoutParams arrowSize=new LinearLayout.LayoutParams(dp(16),dp(16));arrowSize.leftMargin=dp(6);toggle.addView(arrow,arrowSize);toggle.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x227fc5ff),null,null));toggle.setContentDescription("Show speed test details");toggle.setOnClickListener(v->{boolean show=details.getVisibility()!=View.VISIBLE;details.setVisibility(show?View.VISIBLE:View.GONE);more.setText(show?"Less details":"More details");arrow.animate().rotation(show?180:0).setDuration(160).start();toggle.setContentDescription(show?"Hide speed test details":"Show speed test details");});body.addView(toggle);body.addView(details);
  ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(false);scroll.addView(body);dialog=new Dialog(activity);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);dialog.setContentView(scroll);dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setDimAmount(dark?.38f:.22f);dialog.setOnDismissListener(d->close());close.setOnClickListener(v->dialog.dismiss());control.setOnClickListener(v->{if(running){setStatus("Stopping…");control.setEnabled(false);test.close();}else start();});
 }
 void show(){dialog.show();dialog.getWindow().setLayout(Math.min(dp(420),activity.getResources().getDisplayMetrics().widthPixels-dp(24)),WindowManager.LayoutParams.WRAP_CONTENT);}
 private int dp(int value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}
 private TextView text(String value,int size,int color){TextView text=new TextView(activity);text.setText(value);text.setTextColor(color);text.setTextSize(size);text.setIncludeFontPadding(false);text.setGravity(Gravity.CENTER_VERTICAL);return text;}
 private TextView line(LinearLayout parent,String value,int size,int color){TextView text=text(value,size,color);text.setPadding(0,dp(5),0,dp(5));parent.addView(text);return text;}
 private void setStatus(String value){status.setText(value==null?"":value);status.setVisibility(value==null||value.isEmpty()?View.GONE:View.VISIBLE);}
 private TextView metric(LinearLayout parent,String label,String value,int ink,int muted){LinearLayout row=new LinearLayout(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(40));row.addView(text(label,13,muted),new LinearLayout.LayoutParams(0,-2,1));TextView number=text(value,17,ink);number.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);row.addView(number);parent.addView(row);return number;}
 private void metrics(InternetSpeedTest.Result result,boolean live){double speed=Double.isNaN(result.downloadMbps)&&live?result.liveDownloadMbps:result.downloadMbps;download.setText(number(speed));download.setContentDescription("Download speed "+number(speed)+" megabits per second");latency.setText(number(result.latencyMs)+" ms");upload.setText(number(result.uploadMbps)+" Mbps");}
 private static final class Route {final Network network;final String label;final BooleanSupplier valid;final boolean systemDnsRoute;Route(Network n,String label,BooleanSupplier valid,boolean systemDnsRoute){network=n;this.label=label;this.valid=valid;this.systemDnsRoute=systemDnsRoute;}}
 private Route route()throws IOException{
  if(vpn.busy())throw new IOException("Wait for the VPN connection to finish, then start the test.");
  ConnectivityManager cm=(ConnectivityManager)activity.getSystemService(Context.CONNECTIVITY_SERVICE);VpnController.Status original=vpn.status;long connected=vpn.connectedAt;boolean dns=vpn.dnsMode();Network chosen=null;String label;
  if(original==VpnController.Status.CONNECTED){
   for(Network n:cm.getAllNetworks()){NetworkCapabilities caps=cm.getNetworkCapabilities(n);LinkProperties links=cm.getLinkProperties(n);if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)||links==null)continue;boolean full=false;for(RouteInfo entry:links.getRoutes())if(entry.isDefaultRoute())full=true;if(full==dns)continue;for(LinkAddress a:links.getLinkAddresses())if("172.29.91.1".equals(a.getAddress().getHostAddress())&&(chosen==null||n.getNetworkHandle()>chosen.getNetworkHandle()))chosen=n;}
   label=dns?"Normal internet route · DNS-only selected":"Through "+(!vpn.freeMode()?"WARP":vpn.freeCountryName());
  }else{chosen=cm.getActiveNetwork();label="Current system internet connection";}
  if(chosen==null||cm.getNetworkCapabilities(chosen)==null)throw new IOException("No ready internet route. Connect and try again.");
  final Network network=chosen,defaultNetwork=cm.getActiveNetwork();final boolean systemDnsRoute=original==VpnController.Status.CONNECTED&&dns,requireDefault=original!=VpnController.Status.CONNECTED||systemDnsRoute;
  return new Route(network,label,()->cm.getNetworkCapabilities(network)!=null&&vpn.status==original&&vpn.connectedAt==connected&&vpn.dnsMode()==dns&&(!requireDefault||defaultNetwork!=null&&defaultNetwork.equals(cm.getActiveNetwork())),systemDnsRoute);
 }
 private void start(){
  if(running||closed)return;Route route;try{route=route();}catch(IOException e){setStatus(e.getMessage());return;}
  running=true;lastProgress=0;int token=++generation;path.setText(route.label);download.setText("—");latency.setText("— ms");upload.setText("— Mbps");usage.setText("Transferred: 0 B");setStatus("Starting…");control.state(true,false,0);control.setEnabled(true);
  test=new InternetSpeedTest(url->(java.net.HttpURLConnection)(route.systemDnsRoute?url.openConnection():route.network.openConnection(url)),route.valid);InternetSpeedTest run=test;
  worker.execute(()->{String error=null;try{run.run((phase,percent,result,bytes)->activity.runOnUiThread(()->{if(closed||token!=generation)return;setStatus(percent==100?null:phase);lastProgress=percent;control.state(true,false,percent);metrics(result,true);usage.setText(String.format(Locale.US,"Transferred: %.2f MiB",bytes/(1024d*1024)));}));}catch(IOException failure){error=failure.getMessage()==null?"Speed test interrupted. Try again.":failure.getMessage();}catch(Exception failure){error="Could not complete the speed test. Try again.";}finally{run.close();}
   String message=error;activity.runOnUiThread(()->{if(closed||token!=generation)return;running=false;metrics(run.result(),false);setStatus(message);control.setEnabled(true);control.state(false,true,lastProgress);});
  });
 }
 private String number(double value){return Double.isNaN(value)||Double.isInfinite(value)?"—":String.format(Locale.US,"%.1f",value);}
 @Override public void close(){if(closed)return;closed=true;generation++;if(test!=null)test.close();worker.shutdownNow();if(dialog.isShowing())dialog.dismiss();}
}
