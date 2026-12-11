package com.kvpn.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.VpnService;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.wireguard.config.Config;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import android.provider.Settings;

public final class MainActivity extends Activity {
    private int BG=0xFF0B1018, CARD=0xFF141D28, TEXT=0xFFF4F6F8, MUTED=0xFF8B99AA, MINT=0xFFC9F96C, GREEN=0xFF39E58C;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private VpnController vpn;
    private TextView status, title, subtitle, duration, download, upload, route, profileStatus,updateBanner,exitLocation,networkLabel;
    private PowerView power;
    private Dialog networkPicker;
    private boolean dark;
    private int BORDER=0xFFDCE3E9, BADGE=0xFFE5F1EA;
    private boolean provisioning;
    private boolean checkingUpdate,downloadingUpdate;
    private File pendingInstall;
    private AppUpdater.Release availableUpdate;
    private final Runnable refresh = new Runnable() { public void run() { render(); handler.postDelayed(this, 1000); } };

    @Override public void onCreate(Bundle state) {
        dark=getSharedPreferences("settings",0).getBoolean("dark_theme",false);
        setTheme(dark?R.style.AppThemeDark:R.style.AppTheme);
        if(!dark){BG=0xFFF5F7FA;CARD=0xFFFFFFFF;TEXT=0xFF17212E;MUTED=0xFF526173;MINT=0xFF176B4A;GREEN=0xFF087A45;}
        else {BORDER=0xFF23303D;BADGE=0xFF263524;}
        super.onCreate(state); vpn=((KApplication)getApplication()).controller();
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        int lightBars=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int flags=getWindow().getDecorView().getSystemUiVisibility();
        getWindow().getDecorView().setSystemUiVisibility(dark?flags&~lightBars:flags|lightBars);
        if(Build.VERSION.SDK_INT>=29)getWindow().getDecorView().setForceDarkAllowed(false);
        buildUi();
        if(getSharedPreferences("settings",0).getLong("update_checked_at",0)<System.currentTimeMillis()-86400000L)checkUpdates(false);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration){
        super.onConfigurationChanged(configuration);boolean choosing=networkPicker!=null&&networkPicker.isShowing();if(networkPicker!=null)networkPicker.dismiss();buildUi();render();if(choosing)networkMenu();
        if(availableUpdate!=null){updateBanner.setText("Update "+availableUpdate.version+" available · Tap to install");updateBanner.setVisibility(View.VISIBLE);}
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color, int radius, int border) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); if(border!=0)d.setStroke(dp(1),border); return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif",Typeface.NORMAL));
        t.setIncludeFontPadding(false); return t;
    }
    private void gap(LinearLayout layout,int h) { View v=new View(this); layout.addView(v,new LinearLayout.LayoutParams(1,dp(h))); }
    private LinearLayout column() { LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v; }
    private LinearLayout row() { LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v; }
    private void center(TextView t) { t.setGravity(Gravity.CENTER); }
    private ImageButton iconButton(int drawable,String description) {
        ImageButton button=new ImageButton(this);button.setImageResource(drawable);
        button.setImageTintList(android.content.res.ColorStateList.valueOf(TEXT));
        button.setPadding(dp(12),dp(12),dp(12),dp(12));button.setContentDescription(description);button.setTooltipText(description);
        android.util.TypedValue background=new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless,background,true);
        button.setBackgroundResource(background.resourceId);
        return button;
    }
    private void buildUi() {
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);scroll.setBackgroundColor(BG); scroll.setClipToPadding(false);
        LinearLayout root=column();root.setPadding(dp(20),dp(10),dp(20),dp(8));scroll.addView(root);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom());return insets.consumeSystemWindowInsets();
        });
        setContentView(scroll);
        LinearLayout header=row();header.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        ImageButton theme=iconButton(dark?R.drawable.ic_sun:R.drawable.ic_moon,dark?"Switch to light theme":"Switch to dark theme");
        header.addView(theme,new LinearLayout.LayoutParams(dp(48),dp(48)));
        theme.setOnClickListener(v->{getSharedPreferences("settings",0).edit().putBoolean("dark_theme",!dark).apply();recreate();});
        ImageButton settings=iconButton(R.drawable.ic_settings,"Settings and WARP profile");
        header.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));settings.setOnClickListener(v->settings());root.addView(header);
        updateBanner=text("",13,MINT,true);updateBanner.setPadding(dp(14),dp(12),dp(14),dp(12));updateBanner.setBackground(shape(CARD,12,0));updateBanner.setVisibility(View.GONE);updateBanner.setOnClickListener(v->showUpdate(availableUpdate));root.addView(updateBanner);
        gap(root,14);
        LinearLayout chipRow=row();chipRow.setGravity(Gravity.CENTER);
        status=text("●  NOT CONNECTED",11,MUTED,true);status.setPadding(dp(16),dp(10),dp(16),dp(10)); status.setBackground(shape(CARD,24,0));chipRow.addView(status);root.addView(chipRow);
        gap(root,10);
        title=text("Your connection.",24,TEXT,true);center(title);title.setLineSpacing(0,1);root.addView(title);
        gap(root,6);subtitle=text("One tap to connect with free WARP.",14,MUTED,false);center(subtitle);subtitle.setLineSpacing(dp(1),1);subtitle.setMinLines(2);root.addView(subtitle);
        power=new PowerView(this);power.theme(dark);power.setMinimumHeight(dp(200));root.addView(power,new LinearLayout.LayoutParams(-1,0,1));power.setOnClickListener(v->toggle());
        exitLocation=text("",12,GREEN,true);center(exitLocation);exitLocation.setPadding(0,0,0,dp(8));exitLocation.setVisibility(View.INVISIBLE);root.addView(exitLocation,new LinearLayout.LayoutParams(-1,dp(56)));
        duration=text("Tap to connect",12,MUTED,false);duration.setMinLines(2);center(duration);root.addView(duration);gap(root,12);
        LinearLayout connection=row();connection.setPadding(dp(14),dp(12),dp(14),dp(12));connection.setBackground(shape(CARD,20,BORDER));
        TextView network=text("↗",28,MINT,true);connection.addView(network,new LinearLayout.LayoutParams(dp(38),-2));
        LinearLayout networkCopy=column();networkLabel=text("WARP network",15,TEXT,true);networkLabel.setSingleLine(true);networkLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);networkCopy.addView(networkLabel);gap(networkCopy,4);route=text("Automatic route · WireGuard",11,MUTED,false);networkCopy.addView(route);
        connection.addView(networkCopy,new LinearLayout.LayoutParams(0,-2,1));TextView free=text("FREE",10,MINT,true);free.setPadding(dp(9),dp(6),dp(9),dp(6));free.setBackground(shape(BADGE,8,0));connection.addView(free);
        connection.setContentDescription("Choose WARP or Free VPN country");connection.setOnClickListener(v->networkMenu());root.addView(connection);gap(root,8);
        LinearLayout stats=row();download=stat(stats,"↓  DOWNLOADED"); View spacer=new View(this);stats.addView(spacer,new LinearLayout.LayoutParams(dp(12),1));upload=stat(stats,"↑  UPLOADED");root.addView(stats);gap(root,10);
        profileStatus=text("✓  Built-in Free WARP · ready",12,MUTED,false);center(profileStatus);profileStatus.setPadding(0,dp(6),0,dp(6));profileStatus.setOnClickListener(v->profileMenu());root.addView(profileStatus);
        
        TextView version=text("K VPN "+BuildConfig.VERSION_NAME+" · Check for updates",12,MUTED,false);center(version);version.setPadding(0,dp(10),0,dp(10));version.setMinHeight(dp(48));version.setOnClickListener(v->checkUpdates(true));root.addView(version);
        if(getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE)
            buildLandscape(header,chipRow,connection,stats,version);
    }
    private void detach(View view){if(view.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)view.getParent()).removeView(view);}
    private void buildLandscape(LinearLayout header,LinearLayout chip,LinearLayout connection,LinearLayout stats,TextView version){
        // Two columns use the available height directly; rotation does not restart the VPN.
        LinearLayout page=column();page.setBackgroundColor(BG);page.setPadding(dp(16),dp(4),dp(16),dp(4));
        for(View view:new View[]{header,chip,title,subtitle,power,exitLocation,duration,connection,stats,profileStatus,version,updateBanner})detach(view);
        page.addView(header,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout body=row();body.setGravity(Gravity.CENTER_VERTICAL);page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout control=column();control.setGravity(Gravity.CENTER);LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-1,0.42f);left.setMarginEnd(dp(16));body.addView(control,left);
        status.setTextSize(10);status.setPadding(dp(12),dp(6),dp(12),dp(6));control.addView(chip);
        power.setMinimumHeight(0);control.addView(power,new LinearLayout.LayoutParams(-1,0,1));
        duration.setTextSize(10);duration.setMinLines(1);duration.setMaxLines(2);duration.setEllipsize(android.text.TextUtils.TruncateAt.END);control.addView(duration,new LinearLayout.LayoutParams(-1,dp(28)));
        LinearLayout details=column();details.setGravity(Gravity.CENTER_VERTICAL);body.addView(details,new LinearLayout.LayoutParams(0,-1,0.58f));
        title.setVisibility(View.GONE);details.addView(title);
        subtitle.setTextSize(11);subtitle.setMinLines(1);subtitle.setMaxLines(2);subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);subtitle.setGravity(Gravity.START);LinearLayout.LayoutParams sub=new LinearLayout.LayoutParams(-1,dp(30));sub.topMargin=dp(3);details.addView(subtitle,sub);
        exitLocation.setTextSize(10);exitLocation.setMaxLines(2);exitLocation.setPadding(0,0,0,0);exitLocation.setGravity(Gravity.START);details.addView(exitLocation,new LinearLayout.LayoutParams(-1,dp(30)));
        connection.setPadding(dp(10),dp(6),dp(10),dp(6));route.setSingleLine(true);route.setEllipsize(android.text.TextUtils.TruncateAt.END);networkLabel.setTextSize(13);details.addView(connection,new LinearLayout.LayoutParams(-1,dp(48)));
        for(int i=0;i<stats.getChildCount();i++)if(stats.getChildAt(i) instanceof LinearLayout)stats.getChildAt(i).setPadding(dp(10),dp(6),dp(10),dp(6));
        download.setTextSize(16);upload.setTextSize(16);LinearLayout.LayoutParams counters=new LinearLayout.LayoutParams(-1,dp(49));counters.topMargin=dp(6);details.addView(stats,counters);
        profileStatus.setTextSize(10);profileStatus.setSingleLine(true);profileStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);profileStatus.setPadding(0,dp(4),0,0);details.addView(profileStatus,new LinearLayout.LayoutParams(-1,dp(19)));
        FrameLayout footer=new FrameLayout(this);version.setTextSize(10);version.setMinHeight(0);version.setPadding(0,0,0,0);footer.addView(version,new FrameLayout.LayoutParams(-1,-1));updateBanner.setTextSize(11);updateBanner.setPadding(dp(6),dp(4),dp(6),dp(4));footer.addView(updateBanner,new FrameLayout.LayoutParams(-1,-1));details.addView(footer,new LinearLayout.LayoutParams(-1,dp(32)));
        page.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(dp(16)+insets.getSystemWindowInsetLeft(),dp(4)+insets.getSystemWindowInsetTop(),dp(16)+insets.getSystemWindowInsetRight(),dp(4)+insets.getSystemWindowInsetBottom());return insets.consumeSystemWindowInsets();});
        setContentView(page);page.requestApplyInsets();
    }
    private TextView stat(LinearLayout parent,String label) {
        LinearLayout card=column();card.setPadding(dp(14),dp(12),dp(14),dp(12));card.setBackground(shape(CARD,18,0));card.addView(text(label,10,MUTED,true));gap(card,6);
        TextView value=text("0 B",20,TEXT,true);card.addView(value);parent.addView(card,new LinearLayout.LayoutParams(0,-2,1));return value;
    }
    @Override protected void onResume(){super.onResume();vpn.refreshRemote();handler.removeCallbacks(refresh);handler.post(refresh);if(pendingInstall!=null&&getPackageManager().canRequestPackageInstalls())installPendingUpdate();}
    @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
    @Override protected void onDestroy(){if(networkPicker!=null)networkPicker.dismiss();io.shutdown();super.onDestroy();}
    private void render() {
        vpn.checkRemote();
        boolean up=vpn.status==VpnController.Status.CONNECTED, busy=vpn.busy()||provisioning;
        if(busy)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        exitLocation.setVisibility(up?View.VISIBLE:getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?View.GONE:View.INVISIBLE);
        exitLocation.setText(up ? vpn.exitLocation + (vpn.exitIp.isEmpty()?"":"\nVPN IP · "+vpn.exitIp) : "");
        power.state(up,busy);download.setText(vpn.freeMode()?"—":bytes(vpn.rx));upload.setText(vpn.freeMode()?"—":bytes(vpn.tx));
        status.setText(provisioning ? "●  CREATING PROFILE" : up ? (vpn.freeMode()?"●  VPN VERIFIED":"●  WARP VERIFIED") : vpn.status==VpnController.Status.CONNECTING ? "●  CONNECTING" : vpn.status==VpnController.Status.STOPPING ? "●  DISCONNECTING" : vpn.status==VpnController.Status.ERROR ? "●  CONNECTION FAILED" : "●  NOT CONNECTED");
        int stateColor=up?GREEN:busy?(dark?0xFF7DB8FF:0xFF2563EB):(dark?0xFFFFA0A8:0xFFB54752);
        status.setTextColor(stateColor);
        title.setText(up ? "Connected" : busy ? "Connecting…" : "Your connection.");
        subtitle.setText(provisioning ? "Creating a profile for this device…" : vpn.status==VpnController.Status.ERROR ? vpn.message : busy ? vpn.message : up ? (vpn.freeMode()?"Your community VPN connection is active.":"Your internet is routed through WARP.") : vpn.freeMode()?"Choose a country and connect for free.":"One tap to connect with free WARP.");
        duration.setText(up ? "CONNECTED FOR  " + elapsed(SystemClock.elapsedRealtime()-vpn.connectedAt) : busy ? !vpn.freeMode()&&vpn.store.needsDeviceProfile()?"First setup takes longer. Later connections reuse your profile.":"Keep K VPN open while connecting" : "Tap to connect");
        networkLabel.setText(vpn.freeMode()?(vpn.freeAuto()?"Auto · Best available":ExitCountry.label(vpn.freeCountry()))+"  ›":"WARP network  ›");
        route.setText(up||vpn.busy() ? vpn.endpoint : vpn.freeMode()?"Community servers · OpenVPN":"Automatic route · WireGuard");
        profileStatus.setText(vpn.freeMode()?(vpn.usingWarpTransport?"VPN Gate · WARP transport":"VPN Gate · volunteer servers"):vpn.store.usingDefault() ? vpn.store.hasPersonalDefault()?"✓  Built-in Free WARP · personal profile":"✓  Built-in Free WARP · ready" : "✓  Imported configuration · active");
        if(up) vpn.updateStatistics();
    }
    static String bytes(long value) {
        if(value<1024)return value+" B";if(value<1024*1024)return String.format(Locale.US,"%.1f KB",value/1024d);
        if(value<1024L*1024*1024)return String.format(Locale.US,"%.1f MB",value/(1024d*1024));return String.format(Locale.US,"%.2f GB",value/(1024d*1024*1024));
    }
    static String elapsed(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.US,"%02d:%02d:%02d",s/3600,(s/60)%60,s%60);}
    private void toggle() {
        if(provisioning)return;
        if(vpn.status==VpnController.Status.CONNECTED || vpn.status==VpnController.Status.CONNECTING){vpn.disconnect();render();return;}
        if(vpn.status==VpnController.Status.STOPPING)return;
        if(vpn.freeMode()){if(!getSharedPreferences("settings",0).getBoolean("free_terms_accepted",false)){freeConsent();return;}requestConnection();return;}
        if(vpn.store.usingDefault()&&!getSharedPreferences("settings",0).getBoolean("warp_terms_accepted",false)){readyDialog();return;}
        if(!vpn.store.exists()){profileMenu();return;}
        requestConnection();
    }
    private void readyDialog(){
        new AlertDialog.Builder(this).setTitle("Connect with Free WARP")
            .setMessage("K VPN is ready to connect. On your first connection it automatically creates and saves a personal profile for this device. No configuration file is needed.\n\nBy continuing, you accept Cloudflare's consumer terms and privacy policy. K VPN is an independent app.")
            .setNeutralButton("Read terms",(d,w)->open("https://www.cloudflare.com/application/terms/"))
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("warp_terms_accepted",true).apply();requestConnection();}).show();
    }
    private void requestConnection(){
        Intent consent=VpnService.prepare(this);
        if(consent!=null) startActivityForResult(consent,101);else startConnection();
    }
    private void startConnection(){
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},303);
        if(vpn.freeMode()){stopService(new Intent(this,TunnelService.class));vpn.connectRemoteFree();}else{stopService(new Intent(this,FreeVpnService.class));startForegroundService(new Intent(this,TunnelService.class));}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==101){if(result==RESULT_OK)startConnection();else notice("VPN permission needed","K VPN can only connect after you approve Android's VPN connection request.");}
        if(code==202 && result==RESULT_OK && data!=null && data.getData()!=null)importUri(data.getData());
    }
    private void freeConsent(){new AlertDialog.Builder(this).setTitle("Free VPN · privacy")
        .setMessage("Free VPN uses VPN Gate volunteer servers. Countries, speed and availability vary. VPN Gate retains connection logs for 3 months or more; volunteer servers retain packet-header logs for at least 2 weeks. Your source IP and connection details may be recorded. This is not a no-logs service. If you already accepted and set up WARP, your personal WARP profile may carry the community connection on blocked networks. Selected country is the server directory location; IP geolocation may differ. Country lookup uses ipwho.is through the VPN.")
        .setNeutralButton("Read policy",(d,w)->open("https://www.vpngate.net/en/about_abuse.aspx")).setNegativeButton("Cancel",null)
        .setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("free_terms_accepted",true).apply();requestConnection();}).show();}
    private void networkMenu(){
        if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before changing VPN mode or country.");return;}
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout panel=column();panel.setBackgroundColor(BG);panel.setPadding(dp(12),dp(4),dp(12),dp(4));
        Dialog dialog=new Dialog(this,dark?R.style.AppThemeDark:R.style.AppTheme);dialog.setContentView(panel);networkPicker=dialog;
        LinearLayout heading=row();TextView label=text("Choose network",16,TEXT,true);heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        TextView close=text("×",25,MUTED,false);center(close);close.setContentDescription("Close network chooser");close.setOnClickListener(v->dialog.dismiss());heading.addView(close,new LinearLayout.LayoutParams(dp(48),dp(44)));panel.addView(heading);
        LinearLayout countries=column();panel.addView(countries,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout warp=row();warp.setPadding(dp(12),0,dp(12),0);warp.setBackground(shape(CARD,10,BORDER));warp.addView(text("WARP · Automatic location",12,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));warp.addView(text("›",23,MUTED,false));countries.addView(warp,new LinearLayout.LayoutParams(-1,dp(44)));
        warp.setContentDescription("Use WARP automatic location");warp.setOnClickListener(v->{if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED)return;getSharedPreferences("settings",0).edit().putBoolean("free_vpn",false).apply();dialog.dismiss();render();});
        TextView source=text("Finding available countries…",10,MUTED,false);source.setSingleLine(true);source.setEllipsize(android.text.TextUtils.TruncateAt.END);source.setGravity(Gravity.CENTER_VERTICAL);countries.addView(source,new LinearLayout.LayoutParams(-1,dp(26)));
        FrameLayout listArea=new FrameLayout(this);listArea.setBackground(shape(CARD,12,BORDER));countries.addView(listArea,new LinearLayout.LayoutParams(-1,0,1));
        GridView list=new GridView(this);list.setNumColumns(wide?Math.max(2,(getResources().getConfiguration().screenWidthDp-24)/260):1);list.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);list.setHorizontalSpacing(dp(8));list.setVerticalSpacing(dp(2));list.setPadding(dp(3),dp(3),dp(3),dp(3));listArea.addView(list,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout loading=column();loading.setGravity(Gravity.CENTER);loading.setPadding(dp(24),0,dp(24),0);
        ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleLarge);progress.setIndeterminate(true);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(dark?0xFF7DB8FF:0xFF2563EB));progress.setContentDescription("Loading available countries");loading.addView(progress,new LinearLayout.LayoutParams(dp(40),dp(40)));
        TextView loadingLabel=text("Loading countries",12,MUTED,false);center(loadingLabel);LinearLayout.LayoutParams caption=new LinearLayout.LayoutParams(-2,-2);caption.topMargin=dp(12);loading.addView(loadingLabel,caption);listArea.addView(loading,new FrameLayout.LayoutParams(-1,-1));
        java.util.List<String> codes=new java.util.ArrayList<>();java.util.Map<String,Integer> counts=new java.util.HashMap<>();String[] selected={vpn.freeMode()?(vpn.freeAuto()?"AUTO":vpn.freeCountry()):""};
        GateQuality.Result[] quality={new GateQuality.Result(java.util.Collections.emptyMap(),java.util.Collections.emptySet())};java.util.List<GateDirectory.Server> measuredServers=new java.util.ArrayList<>();boolean[] measured={false};
        BaseAdapter adapter=new BaseAdapter(){public int getCount(){return codes.size();}public Object getItem(int position){return codes.get(position);}public long getItemId(int position){return position;}
            public View getView(int position,View recycled,android.view.ViewGroup parent){String code=codes.get(position);LinearLayout item=row();item.setPadding(dp(10),0,dp(10),0);item.setMinimumHeight(dp(44));item.setBackground(shape(code.equals(selected[0])?(dark?0xFF233C55:0xFFE8F0FE):CARD,9,0));TextView country=text(code.equals("AUTO")?"⚡ Auto · Best available":ExitCountry.label(code),12,TEXT,true);country.setSingleLine(true);country.setEllipsize(android.text.TextUtils.TruncateAt.END);item.addView(country,new LinearLayout.LayoutParams(0,-2,1));int count=counts.getOrDefault(code,0);
                LinearLayout detail=column();detail.setGravity(Gravity.END);detail.setPadding(dp(8),0,0,0);
                if(code.equals("AUTO"))detail.addView(text("Automatic",9,MUTED,false));
                else{
                    long ms=measured[0]?quality[0].best(code,measuredServers):Long.MAX_VALUE;
                    String label=measured[0]?quality[0].label(code,measuredServers):"Testing TCP…";
                    boolean reachable=ms!=Long.MAX_VALUE,failed=label.equals("TCP unreachable");
                    int qualityColor=reachable?(ms<=150?GREEN:ms<=300?(dark?0xFFFFBC66:0xFFA65D00):(dark?0xFFFFA0A8:0xFFB54752)):failed?(dark?0xFFFFA0A8:0xFFB54752):MUTED;
                    int strength=reachable?(ms<=150?4:ms<=300?2:1):0;
                    LinearLayout signal=row();signal.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
                    LinearLayout bars=row();bars.setGravity(Gravity.BOTTOM);bars.setContentDescription(reachable?(strength==4?"Good":strength==2?"Fair":"Slow")+" TCP response":"No TCP response sample");
                    for(int barIndex=0;barIndex<4;barIndex++){View barView=new View(MainActivity.this);barView.setBackground(shape(barIndex<strength?qualityColor:MUTED,1,0));barView.setAlpha(barIndex<strength?1f:.25f);LinearLayout.LayoutParams dimensions=new LinearLayout.LayoutParams(dp(3),dp(4+barIndex*3));dimensions.setMarginEnd(dp(2));bars.addView(barView,dimensions);}
                    LinearLayout.LayoutParams iconSize=new LinearLayout.LayoutParams(dp(20),dp(14));iconSize.setMarginEnd(dp(5));signal.addView(bars,iconSize);TextView response=text(label,10,qualityColor,true);signal.addView(response);signal.setTooltipText("TCP response: green ≤150 ms; orange 151–300 ms; red >300 ms. Not mobile signal strength.");detail.addView(signal);
                    TextView total=text(count+" "+(count==1?"server":"servers"),9,MUTED,false);total.setGravity(Gravity.END);total.setPadding(0,dp(3),0,0);detail.addView(total);
                }
                item.addView(detail);return item;}};
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent,view,position,id)->{
            if(position<0||position>=codes.size()||vpn.busy()||vpn.status==VpnController.Status.CONNECTED)return;
            String code=codes.get(position);android.content.SharedPreferences.Editor choice=getSharedPreferences("settings",0).edit().putBoolean("free_vpn",true).putBoolean("free_auto",code.equals("AUTO"));if(!code.equals("AUTO"))choice.putString("free_country",code);choice.apply();dialog.dismiss();render();
        });
        panel.setOnApplyWindowInsetsListener((v,insets)->{
            int left=insets.getSystemWindowInsetLeft(),top=insets.getSystemWindowInsetTop(),right=insets.getSystemWindowInsetRight(),bottom=insets.getSystemWindowInsetBottom();
            if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){android.view.DisplayCutout cutout=insets.getDisplayCutout();left=Math.max(left,cutout.getSafeInsetLeft());top=Math.max(top,cutout.getSafeInsetTop());right=Math.max(right,cutout.getSafeInsetRight());bottom=Math.max(bottom,cutout.getSafeInsetBottom());}
            v.setPadding(dp(12)+left,dp(4)+top,dp(12)+right,dp(4)+bottom);return insets.consumeSystemWindowInsets();
        });
        dialog.show();if(dialog.getWindow()!=null){Window window=dialog.getWindow();window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));window.getDecorView().setPadding(0,0,0,0);window.setStatusBarColor(BG);window.setNavigationBarColor(BG);
            int bars=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;if(!dark)bars|=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;window.getDecorView().setSystemUiVisibility(bars);
            window.setLayout(-1,-1);if(Build.VERSION.SDK_INT>=29)window.getDecorView().setForceDarkAllowed(false);panel.requestApplyInsets();}
        source.setContentDescription("Direct TCP samples, not VPN download speeds. Tap to test again");source.setTooltipText("TCP response samples do not measure VPN download speed.");source.setOnClickListener(v->{dialog.dismiss();networkMenu();});
        io.execute(()->{try{
            GateRepository.Result result=GateRepository.load(this);java.util.Map<String,Integer> loaded=new java.util.HashMap<>();for(GateDirectory.Server server:result.servers)loaded.put(server.country,loaded.getOrDefault(server.country,0)+1);java.util.List<String> sorted=new java.util.ArrayList<>(loaded.keySet());sorted.sort((a,b)->new Locale("",a).getDisplayCountry(Locale.ENGLISH).compareTo(new Locale("",b).getDisplayCountry(Locale.ENGLISH)));
            runOnUiThread(()->{if(isFinishing()||isDestroyed()||!dialog.isShowing())return;loading.setVisibility(View.GONE);counts.putAll(loaded);codes.add("AUTO");codes.addAll(sorted);adapter.notifyDataSetChanged();source.setText("Testing TCP · "+sorted.size()+" countries · "+result.source);});
            if(!dialog.isShowing())return;
            GateQuality.Result tested=GateQuality.scan(result.servers,null,(GateQuality.Protector)null,()->!dialog.isShowing());
            runOnUiThread(()->{if(isFinishing()||isDestroyed()||!dialog.isShowing())return;quality[0]=tested;measuredServers.addAll(result.servers);measured[0]=true;sorted.sort((a,b)->{int speed=Long.compare(tested.best(a,result.servers),tested.best(b,result.servers));return speed!=0?speed:new Locale("",a).getDisplayCountry(Locale.ENGLISH).compareTo(new Locale("",b).getDisplayCountry(Locale.ENGLISH));});codes.clear();codes.add("AUTO");codes.addAll(sorted);adapter.notifyDataSetChanged();String best=sorted.isEmpty()?"":sorted.get(0);String summary=!best.isEmpty()&&tested.best(best,result.servers)!=Long.MAX_VALUE?"Fastest TCP: "+new Locale("",best).getDisplayCountry(Locale.ENGLISH):"No TCP result · Auto uses directory ranking";source.setText(summary+" · "+android.text.format.DateFormat.format("HH:mm",tested.checkedAt)+" · Tap to retest");});
        }catch(Exception error){runOnUiThread(()->{if(isFinishing()||isDestroyed()||!dialog.isShowing())return;loading.setVisibility(View.GONE);source.setText("Could not test countries. Reopen to retry or use WARP.");});}});

    }
    private void settings(){new AlertDialog.Builder(this).setTitle("K VPN settings")
        .setItems(new String[]{"Connection profile", "Endpoint & route", "Check for updates", "Why is first connection slower?", "About & privacy"},(d,which)->{if(which==0)profileMenu();else if(which==1)endpointDialog();else if(which==2)checkUpdates(true);else if(which==3)notice("First connection setup","The first connection finds a working WARP route, creates your device's personal profile, then reconnects and verifies that new profile.\n\nLater connections reuse the encrypted profile and saved endpoint, so they are faster. Timing also depends on your network.");else about();}).setNegativeButton("Close",null).show();}
    private void profileMenu(){
        if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED||provisioning){notice("Disconnect first","Disconnect K VPN before changing your profile or route.");return;}
        new AlertDialog.Builder(this).setTitle(vpn.store.usingDefault()?"Built-in Free WARP · selected":"Imported configuration · selected")
            .setItems(new String[]{"Use built-in Free WARP (default)", "Import a WireGuard .conf file", "Paste a WARP configuration"},(d,which)->{
                if(which==0){vpn.store.useDefault();getSharedPreferences("settings",0).edit().putBoolean("free_vpn",false).apply();render();}else if(which==1){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,202);}else pasteDialog();
            }).setNegativeButton("Cancel",null).show();
    }
    private void importUri(Uri uri){
        provisioning=true;render();io.execute(()->{
            try(InputStream input=getContentResolver().openInputStream(uri)){
                if(input==null)throw new IOException("Cannot open this file.");
                byte[] content=Streams.read(input,65537);if(content.length>65536)throw new IOException("Choose a WireGuard .conf file smaller than 64 KB.");
                saveImported(new String(content,StandardCharsets.UTF_8));
            }catch(Exception e){runOnUiThread(()->{provisioning=false;render();notice("Import failed","Choose a valid WARP WireGuard .conf file with one peer and full IPv4 and IPv6 routes.");});}
        });
    }
    private void pasteDialog(){
        EditText field=new EditText(this);field.setTextColor(TEXT);field.setHintTextColor(MUTED);field.setHint("[Interface]\nPrivateKey = …\nAddress = …\n\n[Peer]\n…");field.setMinLines(7);field.setMaxLines(12);field.setGravity(Gravity.TOP);field.setTextSize(12);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        new AlertDialog.Builder(this).setTitle("Paste WARP .conf").setView(field).setNegativeButton("Cancel",null).setPositiveButton("Import",(d,w)->{
            String value=field.getText().toString();provisioning=true;render();io.execute(()->{try{saveImported(value);}catch(Exception e){runOnUiThread(()->{provisioning=false;render();notice("Invalid profile","Use a standard WARP WireGuard .conf with one peer and full IPv4 and IPv6 routes.");});}});
        }).show();
    }
    private void validate(String text)throws Exception{
        ConfigTools.reserved(text);
        Config config=Config.parse(new ByteArrayInputStream(ConfigTools.wireguardConfig(text).getBytes(StandardCharsets.UTF_8)));
        if(config.getPeers().size()!=1 || !ConfigTools.validEndpoint(ConfigTools.endpoint(text)))throw new IOException("One peer with a valid endpoint is required.");
        boolean v4=false,v6=false;
        for(var ip:config.getPeers().get(0).getAllowedIps()){if(ip.toString().equals("0.0.0.0/0"))v4=true;if(ip.getMask()==0 && ip.getAddress() instanceof java.net.Inet6Address)v6=true;}
        if(!v4||!v6||config.getInterface().getAddresses().isEmpty()||config.getInterface().getDnsServers().isEmpty()||!config.getInterface().getExcludedApplications().isEmpty()||!config.getInterface().getIncludedApplications().isEmpty())throw new IOException("Full IPv4 and IPv6 routes, an address and DNS are required; split tunneling is not supported.");
    }
    private void saveImported(String raw)throws Exception{
        String normalized=ConfigTools.normalize(raw);validate(normalized);vpn.store.saveImported(normalized);getSharedPreferences("settings",0).edit().putBoolean("free_vpn",false).apply();
        runOnUiThread(()->{if(isFinishing()||isDestroyed())return;provisioning=false;render();notice("Profile imported","Profile saved securely, including WARP reserved bytes when present. Amnezia extensions are not supported. Tap Connect to verify WARP access on your network.");});
    }
    private void endpointDialog(){
        if(vpn.status==VpnController.Status.CONNECTED||vpn.busy()){notice("Disconnect first","Disconnect before changing the route.");return;}
        if(!vpn.store.exists()){profileMenu();return;}
        EditText field=new EditText(this);field.setTextColor(TEXT);field.setSingleLine(true);field.setHint("host:port");
        io.execute(()->{try{String endpoint=ConfigTools.endpoint(vpn.store.load());runOnUiThread(()->field.setText(endpoint));}catch(Exception ignored){}});
        CheckBox automatic=new CheckBox(this);automatic.setText(R.string.auto_route);automatic.setTextColor(TEXT);automatic.setChecked(getSharedPreferences("settings",0).getBoolean("auto_endpoint",true));
        LinearLayout content=column();content.setPadding(dp(24),dp(8),dp(24),dp(8));content.addView(field);gap(content,10);content.addView(automatic);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Endpoint & route").setView(content).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String endpoint=field.getText().toString().trim();if(!ConfigTools.validEndpoint(endpoint)){field.setError("Use host:port (port 1–65535)");return;}
            boolean auto=automatic.isChecked();
            io.execute(()->{try{vpn.store.save(ConfigTools.withEndpoint(vpn.store.load(),endpoint));getSharedPreferences("settings",0).edit().putBoolean("auto_endpoint",auto).apply();runOnUiThread(()->{dialog.dismiss();notice("Route saved","K VPN will verify WARP connectivity before showing Connected.");});}catch(Exception e){runOnUiThread(()->notice("Could not save","Import your WARP profile again."));}});
        }));dialog.show();
    }
    private void about(){
        new AlertDialog.Builder(this).setTitle("K VPN · "+BuildConfig.VERSION_NAME)
            .setMessage("Independent Android WARP / Free VPN client using WireGuard and sing-box 1.14.8 (GPLv3+). Not affiliated with Cloudflare.\n\nFree WARP is built in. Temporary shared setup routes are used only to create your device's own profile, then the app switches to that personal profile. If a saved built-in profile fails across routes, automatic recovery checks setup routes, creates one replacement and saves it only after verification. Registration retries have a 30-minute cooldown. Imported profiles are never automatically replaced.\n\nPersonal and imported profiles are encrypted with Android Keystore and excluded from backups.\n\nThe country display makes one HTTPS request per connection to ipwho.is through the VPN. That service sees the VPN exit IP. IP-based country estimates may differ between websites and are not the physical server location.\n\nNo ads, analytics or developer account. Cloudflare processes VPN traffic under its own policies. WARP Connected means an HTTPS trace confirmed WARP. Free VPN Connected means HTTPS worked through the app VPN network. Free mode uses VPN Gate volunteer servers and retains connection logs for 3+ months and packet-header logs for 2+ weeks. Available countries and speed vary. Changing the underlying network may require reconnecting. No always-on kill switch is promised.")
            .setPositiveButton("Done",null).setNegativeButton("Licenses",(d,w)->{try(InputStream input=getAssets().open("GPL-3.0.txt")){notice("GPL-3.0-or-later",new String(Streams.read(input,65536),StandardCharsets.UTF_8));}catch(IOException error){open("https://github.com/focuseyes1989-debug/kvpn");}}).setNeutralButton("Cloudflare privacy",(d,w)->open("https://www.cloudflare.com/application/privacypolicy/")).show();
    }
    private void checkUpdates(boolean manual){
        if(checkingUpdate||downloadingUpdate){if(manual)notice("Update in progress","Please wait for the current update operation.");return;}
        checkingUpdate=true;if(manual)android.widget.Toast.makeText(this,"Checking GitHub for updates…",android.widget.Toast.LENGTH_SHORT).show();
        io.execute(()->{
            try{AppUpdater.Release release=AppUpdater.latest();boolean newer=UpdatePolicy.compareVersions(release.version,BuildConfig.VERSION_NAME)>0;
                getSharedPreferences("settings",0).edit().putLong("update_checked_at",System.currentTimeMillis()).apply();
                runOnUiThread(()->{if(isFinishing()||isDestroyed())return;checkingUpdate=false;availableUpdate=newer?release:null;
                    updateBanner.setVisibility(newer?View.VISIBLE:View.GONE);if(newer)updateBanner.setText(getString(R.string.update_available_banner,release.version));
                    if(manual){if(newer)showUpdate(release);else notice("You're up to date","K VPN "+BuildConfig.VERSION_NAME+" is the latest stable version.");}
                });
            }catch(Exception error){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;checkingUpdate=false;if(manual)new AlertDialog.Builder(this).setTitle("Update check unavailable").setMessage("Check your internet connection and try again. You can also download the latest APK from GitHub Releases.").setPositiveButton("GitHub Releases",(d,w)->open(AppUpdater.RELEASES)).setNegativeButton("Close",null).show();});}
        });
    }
    private void showUpdate(AppUpdater.Release release){
        if(release==null)return;
        new AlertDialog.Builder(this).setTitle("K VPN "+release.version+" is available")
            .setMessage("Installed: "+BuildConfig.VERSION_NAME+"\nDownload: "+String.format(Locale.US,"%.1f MB",release.size/1000000d)+"\n\nYour profiles and settings stay on this device. Android will ask you to approve installation.")
            .setPositiveButton("Download & install",(d,w)->downloadUpdate(release)).setNeutralButton("Release notes",(d,w)->open(AppUpdater.RELEASES)).setNegativeButton("Later",null).show();
    }
    @SuppressWarnings("deprecation") private void downloadUpdate(AppUpdater.Release release){
        if(downloadingUpdate)return;downloadingUpdate=true;AtomicBoolean canceled=new AtomicBoolean();
        ProgressDialog progress=new ProgressDialog(this);progress.setTitle("Downloading K VPN update");progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(100);progress.setCancelable(false);progress.setButton(DialogInterface.BUTTON_NEGATIVE,"Cancel",(d,w)->canceled.set(true));progress.show();
        io.execute(()->{
            try{File file=AppUpdater.download(getApplicationContext(),release,value->runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())progress.setProgress(value);}),canceled);
                runOnUiThread(()->{if(isFinishing()||isDestroyed())return;downloadingUpdate=false;progress.dismiss();pendingInstall=file;installPendingUpdate();});
            }catch(Exception error){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;downloadingUpdate=false;progress.dismiss();if(!canceled.get())notice("Update not installed",error instanceof IOException?error.getMessage():"Could not verify this update. Try again or use GitHub Releases.");});}
        });
    }
    @SuppressWarnings("deprecation") private void installPendingUpdate(){
        if(pendingInstall==null)return;
        if(!getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(this).setTitle("Allow K VPN updates")
                .setMessage("Android needs your permission for K VPN to open the update installer. Enable Allow from this source on the next screen, then return here. You will still approve the update in Android's installer.")
                .setPositiveButton("Open Android settings",(d,w)->{try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(ActivityNotFoundException e){notice("Settings unavailable","Open Android Settings to allow app updates from K VPN, or download the APK from GitHub Releases.");}})
                .setNegativeButton("Later",(d,w)->pendingInstall=null).show();return;
        }
        File file=pendingInstall;pendingInstall=null;
        try{AppUpdater.validateApk(this,file);Uri uri=new Uri.Builder().scheme("content").authority(getPackageName()+".updates").path("/apk").build();
            Intent install=new Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);install.setClipData(ClipData.newRawUri("K VPN update",uri));startActivity(install);
        }catch(Exception error){notice("Update not installed","Android could not open this verified update. Please use GitHub Releases.");}
    }
    private void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException e){notice("Open in browser",url);}}
    private void notice(String title,String message){if(!isFinishing()&&!isDestroyed())new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK",null).show();}
}
