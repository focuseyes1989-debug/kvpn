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
    private TextView status, title, subtitle, duration, download, upload, route, profileStatus,exitLocation,networkLabel;
    private PowerView power;
    private TextView connectionLogText;private ScrollView connectionLogScroll;private long renderedLogRevision=-1;
    private final ConnectionErrorNotice connectionError=new ConnectionErrorNotice();private AlertDialog connectionErrorDialog;private boolean resumed;
    private LinearLayout vipBadge;private ImageView vipBadgeIcon;private TextView vipBadgeText;private org.json.JSONObject vipAccount;private boolean vipLoading,vipPageShowing,vipRefreshQueued;private Runnable vipPageRender;private long vipFileTime=-1;
    private Dialog networkPicker;
    private final PageTransition pageTransition=new PageTransition();
    private final PageSwipeGesture pageSwipe=new PageSwipeGesture();
    private NavigationBarView activeNavigationBar;private float navigationPosition;private long navigationDeadline;
    private final PendingNetworkSelection networkSelection=new PendingNetworkSelection();
    private SpeedTestDialog speedTestDialog;
    private boolean outlinePickerShowing,settingsPageShowing;
    private boolean dark;
    private int BORDER=0xFFDCE3E9, BADGE=0xFFE5F1EA;
    private boolean provisioning;
    private boolean checkingUpdate,downloadingUpdate;
    private File pendingInstall;
    private AppUpdater.Release availableUpdate;
    private ImageButton updateNotification;
    private long lastUiLease;
    private final Runnable refresh = new Runnable() { public void run() {long now=SystemClock.elapsedRealtime();if(now-lastUiLease>=ConnectionMonitorPolicy.UI_RENEW_MS){NativeVpnIpc.observe(MainActivity.this,true);lastUiLease=now;}render();handler.postDelayed(this,vpn.status==VpnController.Status.CONNECTED?2000:1000);} };

    @Override public void onCreate(Bundle state) {
        palette(getSharedPreferences("settings",0).getBoolean("dark_theme",false));
        super.onCreate(state);if(state!=null)connectionError.restore(state.getBoolean("connection_error_active"),state.getBoolean("connection_error_shown"),state.getString("connection_error_text","")); vpn=((KApplication)getApplication()).controller();
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        int lightBars=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int flags=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        getWindow().getDecorView().setSystemUiVisibility(dark?flags&~lightBars:flags|lightBars);
        if(Build.VERSION.SDK_INT>=29)getWindow().getDecorView().setForceDarkAllowed(false);
        buildUi();if(state!=null&&state.getBoolean("settings_page",false))settings();
        if(getSharedPreferences("settings",0).getLong("update_checked_at",0)<System.currentTimeMillis()-86400000L)checkUpdates(false);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration){
        pageTransition.cancel();syncNavigationSelection();super.onConfigurationChanged(configuration);boolean choosing=networkPicker!=null&&networkPicker.isShowing(),choosingOutline=outlinePickerShowing,choosingVip=vipPageShowing;retirePicker();buildUi();render();if(settingsPageShowing)settings();if(choosing){if(choosingVip)vipPage();else if(choosingOutline)outlineMenu();else networkMenu();}
        refreshUpdateNotification();
    }
    private void palette(boolean next){dark=next;setTheme(dark?R.style.AppThemeDark:R.style.AppTheme);BG=dark?0xFF12323C:0xFFB9E6EC;CARD=dark?0xFF141D28:0xFFFFFFFF;TEXT=dark?0xFFF4F6F8:0xFF17212E;MUTED=dark?0xFFC3D2E0:0xFF34485C;MINT=dark?0xFFC9F96C:0xFF176B4A;GREEN=dark?0xFF39E58C:0xFF087A45;BORDER=dark?0xFF23303D:0xFFDCE3E9;BADGE=dark?0xFF263524:0xFFE5F1EA;}
    @Override protected void onSaveInstanceState(Bundle state){state.putBoolean("settings_page",settingsPageShowing);state.putBoolean("connection_error_active",connectionError.active());state.putBoolean("connection_error_shown",connectionError.shown());state.putString("connection_error_text",connectionError.message());super.onSaveInstanceState(state);}
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color, int radius, int border) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); if(border!=0)d.setStroke(dp(1),border); return d;
    }
    private android.graphics.drawable.Drawable glass(int radius,boolean clickable){return SoftGlassDrawable.create(dark,getResources().getDisplayMetrics().density,radius,clickable);}
    private void glassTouch(View view){view.setOnTouchListener((v,event)->{if(!v.isEnabled()||!android.animation.ValueAnimator.areAnimatorsEnabled())return false;int action=event.getActionMasked();if(action==MotionEvent.ACTION_DOWN)v.animate().scaleX(.98f).scaleY(.98f).setDuration(110).start();else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)v.animate().scaleX(1).scaleY(1).setDuration(180).start();return false;});}
    private AlertDialog.Builder glassDialogs(){return new AlertDialog.Builder(this){@Override public AlertDialog create(){AlertDialog dialog=super.create();dialog.setOnShowListener(v->SoftGlassDrawable.dialog(dialog,dark,getResources().getDisplayMetrics().density));return dialog;}};}
    private void onGlassDialogShow(AlertDialog dialog,DialogInterface.OnShowListener listener){dialog.setOnShowListener(d->{SoftGlassDrawable.dialog(dialog,dark,getResources().getDisplayMetrics().density);listener.onShow(d);});}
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
    private TextView ispBadge;
    private IspColumn originalDetails,exitDetails;
    private boolean ispEnabled;
    private final class IspColumn {
        final TextView heading,name,meta,location,address;
        final ScrollView scroller;
        IspColumn(LinearLayout parent,int accent){
            scroller=new ScrollView(MainActivity.this);
            scroller.setVerticalScrollBarEnabled(false);
            LinearLayout card=column();card.setPadding(dp(10),dp(9),dp(8),dp(9));
            scroller.addView(card);
            parent.addView(scroller,new LinearLayout.LayoutParams(0,-1,1));
            heading=line(card,11,accent,true);
            name=line(card,13,TEXT,true);name.setMinLines(2);name.setPadding(0,dp(3),0,dp(2));
            meta=line(card,11,MUTED,false);
            location=line(card,11,MUTED,false);
            address=line(card,11,MUTED,false);
        }
        TextView line(LinearLayout card,int size,int color,boolean bold){
            TextView v=text("",size,color,bold);v.setPadding(0,dp(1),0,dp(1));card.addView(v);return v;
        }
        void display(String title,IspLookup.Slot slot,String fallback,boolean hide){
            IspInfo data=slot.info;
            String provider=data==null?(slot.loading?"Checking…":fallback):data.provider;
            if(!name.getText().toString().equals(provider))scroller.scrollTo(0,0);
            put(heading,title);put(name,provider);
            put(meta,data==null?"":(data.asn.isEmpty()?"":data.asn+" · ")+data.ms+" ms");
            put(location,data==null?"":data.location);
            put(address,data==null?"":data.addressLabel(hide));
        }
        void put(TextView label,String value){if(!value.contentEquals(label.getText()))label.setText(value);}
    }
    private View ispPanel(){
        LinearLayout panel=row();panel.setBackground(vipCardSurface(false));
        originalDetails=new IspColumn(panel,dark?0xff91c8ff:0xff2058ab);
        View divider=new View(this);divider.setBackgroundColor(dark?0x30ffffff:0x20000000);
        LinearLayout.LayoutParams rule=new LinearLayout.LayoutParams(dp(1),-1);rule.setMargins(0,dp(12),0,dp(12));panel.addView(divider,rule);
        exitDetails=new IspColumn(panel,GREEN);
        return panel;
    }
    private void enableIsp(){
        glassDialogs().setTitle("Show ISP details?")
            .setMessage("IPinfo sees your public IP before connection and your VPN exit IP when connected. Your router may already use a VPN. Locations are approximate and ms measures HTTPS response time. Results stay in memory. Turn off in Settings.")
            .setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,w)->setIsp(true)).show();
    }
    private void setIsp(boolean enabled){
        ispEnabled=enabled;getSharedPreferences("settings",0).edit().putBoolean("isp_enabled",enabled).apply();
        vpn.isp.reset();
        if(settingsPageShowing)settings();else showHomePage();
    }
    private void renderIsp(boolean force){
        if(ispBadge==null||!resumed||!ispEnabled||originalDetails==null)return;
        IspLookup lookup=vpn.isp;lookup.update(this,vpn,true,force);
        IspLookup.Slot original=lookup.original,exit=lookup.exit;
        boolean up=vpn.status==VpnController.Status.CONNECTED;
        String label=original.info==null?lookup.link:original.info.provider;
        if(!label.contentEquals(ispBadge.getText()))ispBadge.setText(label);
        String type=original.network==null?"":" · "+original.type;
        originalDetails.display("Original ISP"+type,original,original.network==null?(up?"Check before connecting":"No direct connection"):"Provider unavailable",false);
        exitDetails.display("VPN exit ISP",exit,!up?(vpn.status==VpnController.Status.CONNECTING?"Connecting…":"Not connected"):vpn.dnsMode()?"DNS only · Same IP":"Provider unavailable",
            vpn.vipMode()||vpn.privateOutlineMode()||vpn.privateOpenVpnMode()||vpn.psiphonMode());
    }
    private void buildUi() {
        ResponsiveHomeLayout root=new ResponsiveHomeLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(8),dp(6),dp(8),dp(8));
        LinearLayout homePage=column();homePage.setBackground(new NetworkBackdrop(this,dark,BG));homePage.addView(root,new LinearLayout.LayoutParams(-1,0,1));homePage.addView(navigationBar("Home",null));applyPageInsets(homePage);
        setContentView(homePage);homePage.requestApplyInsets();
        LinearLayout header=row();header.setGravity(Gravity.CENTER_VERTICAL);
        vipBadge=row();vipBadge.setPadding(dp(12),0,dp(12),0);vipBadge.setFocusable(true);
        android.util.TypedValue vipFeedback=new android.util.TypedValue();getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless,vipFeedback,true);vipBadge.setBackgroundResource(vipFeedback.resourceId);
        vipBadgeIcon=new ImageView(this);vipBadgeIcon.setImageResource(R.drawable.ic_network_vip);vipBadgeIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);vipBadge.addView(vipBadgeIcon,new LinearLayout.LayoutParams(dp(24),dp(24)));
        vipBadgeText=text("VIP",13,MUTED,true);vipBadgeText.setPadding(dp(7),0,0,0);vipBadgeText.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);vipBadge.addView(vipBadgeText);
        vipBadge.setOnClickListener(v->navigatePage("VIP",null));header.addView(vipBadge,new LinearLayout.LayoutParams(-2,dp(48)));
        ispEnabled=getSharedPreferences("settings",0).getBoolean("isp_enabled",false);
        originalDetails=exitDetails=null;
        ispBadge=text("ISP",12,TEXT,true);ispBadge.setGravity(Gravity.CENTER_VERTICAL);
        ispBadge.setSingleLine();ispBadge.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ispBadge.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_isp,0,0,0);
        ispBadge.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(TEXT));
        ispBadge.setCompoundDrawablePadding(dp(5));ispBadge.setPadding(0,0,dp(3),0);
        ispBadge.setFocusable(true);ispBadge.setOnClickListener(v->{if(ispEnabled)renderIsp(true);else enableIsp();});
        ispBadge.setTooltipText(ispEnabled?"Refresh ISP information":"Enable ISP information");
        ispBadge.setContentDescription(ispBadge.getTooltipText());
        header.addView(ispBadge,new LinearLayout.LayoutParams(0,dp(48),1));
        updateNotification=iconButton(R.drawable.ic_update_notification,"App update available");header.addView(updateNotification,new LinearLayout.LayoutParams(dp(48),dp(48)));updateNotification.setOnClickListener(v->{if(availableUpdate!=null)showUpdate(availableUpdate);else checkUpdates(true);});refreshUpdateNotification();
        ImageButton theme=iconButton(dark?R.drawable.ic_material_light_mode:R.drawable.ic_material_dark_mode,dark?"Switch to light theme":"Switch to dark theme");
        header.addView(theme,new LinearLayout.LayoutParams(dp(48),dp(48)));
        theme.setOnClickListener(v->{getSharedPreferences("settings",0).edit().putBoolean("dark_theme",!dark).apply();recreate();});
        ImageButton speed=iconButton(R.drawable.ic_material_speed,"Internet speed test");header.addView(speed,new LinearLayout.LayoutParams(dp(48),dp(48)));speed.setOnClickListener(v->speedTest());
        ImageButton settings=iconButton(R.drawable.ic_material_settings,"Settings and WARP profile");
        header.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));settings.setOnClickListener(v->navigatePage("Settings",null));root.addView(header);

        gap(root,14);
        LinearLayout chipRow=row();chipRow.setGravity(Gravity.CENTER);
        status=text("●  Not connected",13,MUTED,true);status.setPadding(dp(16),dp(10),dp(16),dp(10)); status.setBackgroundColor(android.graphics.Color.TRANSPARENT);status.setSingleLine(true);status.setEllipsize(android.text.TextUtils.TruncateAt.END);status.setGravity(Gravity.CENTER);status.setIncludeFontPadding(false);chipRow.addView(status,new LinearLayout.LayoutParams(-1,dp(40)));root.addView(chipRow,new LinearLayout.LayoutParams(-1,dp(40)));
        title=text("",24,TEXT,true);title.setVisibility(View.GONE);root.addView(title);
        subtitle=text("",12,MUTED,false);center(subtitle);subtitle.setPadding(0,dp(6),0,0);subtitle.setVisibility(View.GONE);subtitle.setMaxLines(2);subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);reserveSlot(root,subtitle,36);
        power=new PowerView(this);power.theme(dark);power.setMinimumHeight(0);root.addView(power,new LinearLayout.LayoutParams(-1,0,1));power.setOnClickListener(v->toggle());
        exitLocation=text("",12,GREEN,true);center(exitLocation);exitLocation.setPadding(0,0,0,dp(8));exitLocation.setVisibility(View.INVISIBLE);root.addView(exitLocation,new LinearLayout.LayoutParams(-1,dp(56)));
        duration=text("",12,TEXT,false);duration.setVisibility(View.GONE);duration.setMinLines(1);duration.setMaxLines(2);duration.setEllipsize(android.text.TextUtils.TruncateAt.END);center(duration);reserveSlot(root,duration,36);gap(root,12);
        LinearLayout networkDock=column();root.addView(networkDock,new LinearLayout.LayoutParams(-1,dp(190)));
        LinearLayout connection=row();connection.setPadding(dp(14),dp(12),dp(14),dp(12));connection.setBackground(vipCardSurface(true));connection.setElevation(0);glassTouch(connection);
        TextView network=text("↗",28,MINT,true);connection.addView(network,new LinearLayout.LayoutParams(dp(38),-2));
        LinearLayout networkCopy=column();networkLabel=text("WARP network",15,TEXT,true);networkLabel.setSingleLine(true);networkLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);networkCopy.addView(networkLabel);gap(networkCopy,4);route=text("Automatic route · WireGuard",11,MUTED,false);route.setSingleLine(true);route.setEllipsize(android.text.TextUtils.TruncateAt.END);networkCopy.addView(route);
        connection.addView(networkCopy,new LinearLayout.LayoutParams(0,-2,1));ImageView networkChevron=new ImageView(this);networkChevron.setImageResource(R.drawable.ic_speed_chevron);networkChevron.setRotation(-90);networkChevron.setImageTintList(android.content.res.ColorStateList.valueOf(MUTED));networkChevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);connection.addView(networkChevron,new LinearLayout.LayoutParams(dp(18),dp(18)));
        connection.setContentDescription("Choose VPN network");connection.setOnClickListener(v->navigatePage("Networks",null));networkDock.addView(connection,new LinearLayout.LayoutParams(-1,dp(64)));gap(networkDock,8);
        LinearLayout stats=row();download=stat(stats,"DOWNLOAD",R.drawable.ic_download); View spacer=new View(this);stats.addView(spacer,new LinearLayout.LayoutParams(dp(12),1));upload=stat(stats,"UPLOAD",R.drawable.ic_upload);networkDock.addView(stats,new LinearLayout.LayoutParams(-1,dp(76)));gap(networkDock,10);
        profileStatus=text("✓  Built-in Free WARP · ready",12,TEXT,false);center(profileStatus);profileStatus.setPadding(0,dp(6),0,dp(6));profileStatus.setOnClickListener(v->{if(vpn.vipMode())vipPage();else profileMenu();});profileStatus.setVisibility(vpn.vipMode()||vpn.psiphonMode()?View.INVISIBLE:View.VISIBLE);profileStatus.setSingleLine(true);profileStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);reserveSlot(networkDock,profileStatus,32);

        buildDashboard(header,chipRow,connection,stats);
    }
    private void applyPageInsets(View page){
        page.setPadding(dp(12),dp(4),dp(12),dp(4));page.setOnApplyWindowInsetsListener((v,insets)->{
            int left=insets.getSystemWindowInsetLeft(),top=insets.getSystemWindowInsetTop(),right=insets.getSystemWindowInsetRight(),bottom=insets.getSystemWindowInsetBottom();
            if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){android.view.DisplayCutout cutout=insets.getDisplayCutout();left=Math.max(left,cutout.getSafeInsetLeft());top=Math.max(top,cutout.getSafeInsetTop());right=Math.max(right,cutout.getSafeInsetRight());bottom=Math.max(bottom,cutout.getSafeInsetBottom());}
            v.setPadding(dp(12)+left,dp(4)+top,dp(12)+right,dp(4)+bottom);return insets.consumeSystemWindowInsets();
        });
    }
    private LinearLayout navigationBar(String selected,Dialog owner){
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        String[] labels={"Home","Networks","VIP","Settings"};int selectedIndex=java.util.Arrays.asList(labels).indexOf(selected);NavigationBarView bar=new NavigationBarView(this,dark,navigationPosition,selectedIndex,navigationDeadline,value->navigationPosition=value);activeNavigationBar=bar;bar.setPadding(dp(8),dp(5),dp(8),dp(5));bar.setBackground(vipCardSurface(false));bar.setContentDescription("Main navigation");bar.setTag("main_navigation");
        int[] icons={R.drawable.ic_nav_home,R.drawable.ic_network_dns,R.drawable.ic_network_vip,R.drawable.ic_settings};
        for(int i=0;i<labels.length;i++){String destination=labels[i];boolean active=selected.equals(destination);LinearLayout tab=wide?row():column();tab.setGravity(Gravity.CENTER);tab.setPadding(dp(5),dp(4),dp(5),dp(4));tab.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x227fc5ff),shape(android.graphics.Color.TRANSPARENT,16,0),shape(0xffffffff,16,0)));tab.setFocusable(true);tab.setSelected(active);tab.setContentDescription(destination+(active?", selected":""));
            ImageView icon=new ImageView(this);icon.setImageResource(icons[i]);icon.setImageTintList(android.content.res.ColorStateList.valueOf(active?(dark?0xff7db8ff:0xff245c93):MUTED));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams iconSize=new LinearLayout.LayoutParams(dp(20),dp(20));if(wide)iconSize.setMarginEnd(dp(8));tab.addView(icon,iconSize);TextView caption=text(destination,10,active?(dark?0xff7db8ff:0xff245c93):MUTED,true);caption.setIncludeFontPadding(false);caption.setGravity(Gravity.CENTER);caption.setSingleLine(true);caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams captionSize=new LinearLayout.LayoutParams(-2,dp(wide?24:16));if(!wide)captionSize.topMargin=dp(3);tab.addView(caption,captionSize);bar.addView(tab,new LinearLayout.LayoutParams(0,dp(wide?42:50),1));
            tab.setOnClickListener(v->{if(active)return;navigatePage(destination,owner);});
        }return bar;
    }
    private int currentNavigationIndex(){return settingsPageShowing?3:networkPicker!=null&&networkPicker.isShowing()?(vipPageShowing?2:1):0;}
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int action=event.getActionMasked();float density=getResources().getDisplayMetrics().density;
        if(action==MotionEvent.ACTION_DOWN){
            View page=pageContent(getWindow());android.graphics.Rect bounds=new android.graphics.Rect();boolean allowed=page!=null&&page.getGlobalVisibleRect(bounds)&&!pageTransition.running();
            float x=event.getRawX(),y=event.getRawY();allowed=allowed&&x>bounds.left+24*density&&x<bounds.right-24*density&&y>bounds.top+56*density;
            if(activeNavigationBar!=null){android.graphics.Rect nav=new android.graphics.Rect();if(activeNavigationBar.getGlobalVisibleRect(nav)&&y>=nav.top)allowed=false;}
            if(page!=null&&swipeControlAt(page,x,y))allowed=false;
            pageSwipe.begin(event.getX()/density,event.getY()/density,allowed,currentNavigationIndex());
        }
        boolean wasClaimed=pageSwipe.claimed();boolean claimed=pageSwipe.move(event.getX()/density,event.getY()/density,event.getPointerCount(),action==MotionEvent.ACTION_CANCEL);
        if(claimed&&!wasClaimed){MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();}
        if(claimed){if(action==MotionEvent.ACTION_UP){int target=pageSwipe.finish(event.getX()/density,event.getY()/density);if(target>=0)navigatePage(new String[]{"Home","Networks","VIP","Settings"}[target],networkPicker);}else if(action==MotionEvent.ACTION_CANCEL)pageSwipe.reset();return true;}
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)pageSwipe.reset();
        return super.dispatchTouchEvent(event);
    }
    private boolean swipeControlAt(View view,float x,float y){
        if(view.getVisibility()!=View.VISIBLE)return false;android.graphics.Rect rect=new android.graphics.Rect();if(!view.getGlobalVisibleRect(rect)||!rect.contains((int)x,(int)y))return false;
        if(view instanceof EditText||view instanceof SeekBar||view instanceof HorizontalScrollView||view instanceof TextView&&((TextView)view).isTextSelectable())return true;
        if(view instanceof PowerView){int[] origin=new int[2];view.getLocationOnScreen(origin);return ((PowerView)view).containsTouch(x-origin[0],y-origin[1]);}
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=group.getChildCount()-1;i>=0;i--)if(swipeControlAt(group.getChildAt(i),x,y))return true;}return false;
    }
    private void syncNavigationSelection(){int index=settingsPageShowing?3:networkPicker!=null&&networkPicker.isShowing()?(vipPageShowing?2:1):0;if(activeNavigationBar!=null)activeNavigationBar.select(index,SystemClock.uptimeMillis());}
    private View pageContent(Window window){View content=window==null?null:window.findViewById(android.R.id.content);return content instanceof android.view.ViewGroup&&((android.view.ViewGroup)content).getChildCount()>0?((android.view.ViewGroup)content).getChildAt(0):content;}
    private InlinePage newInlinePage(){return new InlinePage(this,dark?R.style.AppThemeDark:R.style.AppTheme,page->{if(networkPicker==page){networkPicker=null;showHomePage();}});}
    private void retirePicker(){Dialog previous=networkPicker;networkPicker=null;if(previous instanceof InlinePage)((InlinePage)previous).retire();else if(previous!=null)previous.dismiss();}
    private void navigatePage(String destination,Dialog owner){
        if(pageTransition.running())return;
        String current=settingsPageShowing?"Settings":networkPicker!=null&&networkPicker.isShowing()?(vipPageShowing?"VIP":"Networks"):"Home";java.util.List<String> tabs=java.util.Arrays.asList("Home","Networks","VIP","Settings");int direction=tabs.indexOf(destination)>=tabs.indexOf(current)?1:-1;navigationDeadline=SystemClock.uptimeMillis()+220;if(activeNavigationBar!=null)activeNavigationBar.select(tabs.indexOf(destination),navigationDeadline);
        pageTransition.run(this,pageContent(getWindow()),()->{retirePicker();if(destination.equals("Home"))showHomePage();else if(destination.equals("Networks"))networkMenu();else if(destination.equals("VIP"))vipPage();else if(destination.equals("Settings"))settings();},()->pageContent(getWindow()),()->{},direction);
    }
    private void reserveSlot(LinearLayout parent,View content,int height){
        FrameLayout slot=new FrameLayout(this);slot.addView(content,new FrameLayout.LayoutParams(-1,-1));parent.addView(slot,new LinearLayout.LayoutParams(-1,dp(height)));
    }
    private void detach(View view){if(view.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)view.getParent()).removeView(view);}
    private LinearLayout connectionLogPanel(){
        LinearLayout panel=column();panel.setPadding(dp(12),dp(6),dp(12),dp(10));panel.setBackground(vipCardSurface(false));panel.setContentDescription("Connection log panel");
        LinearLayout heading=row();heading.addView(text("Connection log",12,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));ImageButton clear=iconButton(R.drawable.ic_log_clear,"Clear connection log");clear.setPadding(dp(8),dp(8),dp(8),dp(8));heading.addView(clear,new LinearLayout.LayoutParams(dp(40),dp(36)));panel.addView(heading);
        connectionLogScroll=new ScrollView(this);connectionLogScroll.setFillViewport(false);connectionLogScroll.setVerticalScrollBarEnabled(true);connectionLogScroll.setContentDescription("Connection events");connectionLogText=text("",11,MUTED,false);connectionLogText.setTypeface(Typeface.MONOSPACE);connectionLogText.setLineSpacing(dp(5),1);connectionLogText.setTextIsSelectable(true);connectionLogText.setPadding(0,dp(3),0,dp(6));connectionLogScroll.addView(connectionLogText,new ScrollView.LayoutParams(-1,-2));panel.addView(connectionLogScroll,new LinearLayout.LayoutParams(-1,0,1));renderedLogRevision=-1;
        clear.setOnClickListener(v->{vpn.history.clear();refreshConnectionLog();});refreshConnectionLog();return panel;
    }
    private CharSequence coloredConnectionLog(String text){
        android.text.SpannableString styled=new android.text.SpannableString(text);
        var connected=java.util.regex.Pattern.compile("\\[INFO\\] (Connected)\\b").matcher(text);while(connected.find())styled.setSpan(new android.text.style.ForegroundColorSpan(GREEN),connected.start(1),connected.end(1),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        var failed=java.util.regex.Pattern.compile("\\[ERROR\\][^\\n]*").matcher(text);while(failed.find())styled.setSpan(new android.text.style.ForegroundColorSpan(dark?0xFFFFA0A8:0xFFB54752),failed.start(),failed.end(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return styled;
    }
    private void refreshConnectionLog(){
        vpn.observeLog();long revision=vpn.history.revision();if(connectionLogText==null||revision==renderedLogRevision)return;boolean follow=!connectionLogScroll.canScrollVertically(1);connectionLogText.setText(coloredConnectionLog(vpn.history.text()));renderedLogRevision=revision;if(follow)connectionLogScroll.post(()->{if(connectionLogScroll!=null)connectionLogScroll.fullScroll(View.FOCUS_DOWN);});
    }
    private void buildDashboard(LinearLayout header,LinearLayout chip,LinearLayout connection,LinearLayout stats){
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        for(View view:new View[]{header,chip,power,exitLocation,connection,stats,title,subtitle,duration,profileStatus})detach(view);
        LinearLayout page=column();page.setBackground(new NetworkBackdrop(this,dark,BG));page.addView(header,new LinearLayout.LayoutParams(-1,dp(48)));
        power.compact(true);
        if(!wide){
            HomeDashboardLayout body=new HomeDashboardLayout(this);body.setPadding(dp(8),0,dp(8),dp(6));page.addView(body,new LinearLayout.LayoutParams(-1,0,1));body.addView(chip,new LinearLayout.LayoutParams(-1,dp(28)));body.addView(stats,new LinearLayout.LayoutParams(-1,dp(68)));LinearLayout.LayoutParams networkSize=new LinearLayout.LayoutParams(-1,dp(56));networkSize.topMargin=dp(5);if(!ispEnabled)body.addView(exitLocation,new LinearLayout.LayoutParams(-1,dp(26)));LinearLayout.LayoutParams logSize=new LinearLayout.LayoutParams(-1,0,1);logSize.topMargin=dp(4);body.addView(connectionLogPanel(),logSize);
            if(ispEnabled){
                LinearLayout.LayoutParams infoSize=new LinearLayout.LayoutParams(-1,dp(128));
                infoSize.topMargin=dp(6);body.addView(ispPanel(),infoSize);
            }
            body.addView(power,new LinearLayout.LayoutParams(-1,dp(84)));body.addView(connection,networkSize);body.bind(chip,power,connection,stats,ispEnabled?null:exitLocation);
        }else{
            LinearLayout columns=row();columns.setGravity(Gravity.TOP);page.addView(columns,new LinearLayout.LayoutParams(-1,0,1));LinearLayout controls=column(),details=column();LinearLayout.LayoutParams controlSize=new LinearLayout.LayoutParams(0,-1,.43f);controlSize.setMarginEnd(dp(10));columns.addView(controls,controlSize);columns.addView(details,new LinearLayout.LayoutParams(0,-1,.57f));
            status.setPadding(dp(8),dp(2),dp(8),dp(2));status.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(24)));controls.addView(chip,new LinearLayout.LayoutParams(-1,dp(24)));for(int i=0;i<stats.getChildCount();i++)if(stats.getChildAt(i) instanceof LinearLayout)stats.getChildAt(i).setPadding(dp(10),dp(5),dp(10),dp(5));download.setTextSize(17);upload.setTextSize(17);controls.addView(stats,new LinearLayout.LayoutParams(-1,dp(54)));connection.setPadding(dp(12),dp(6),dp(12),dp(6));networkLabel.setTextSize(13);LinearLayout.LayoutParams logSize=new LinearLayout.LayoutParams(-1,0,1);logSize.topMargin=dp(6);if(ispEnabled){
                controls.addView(connectionLogPanel(),logSize);
                details.addView(ispPanel(),new LinearLayout.LayoutParams(-1,0,1));
            }else details.addView(connectionLogPanel(),logSize);
            details.addView(power,new LinearLayout.LayoutParams(-1,dp(84)));details.addView(connection,new LinearLayout.LayoutParams(-1,dp(48)));
        }
        page.addView(navigationBar("Home",null));applyPageInsets(page);setContentView(page);page.requestApplyInsets();
    }
    private void buildLandscape(LinearLayout header,LinearLayout chip,LinearLayout connection,LinearLayout stats){
        // Two columns use the available height directly; rotation does not restart the VPN.
        LinearLayout page=column();page.setBackground(new NetworkBackdrop(this,dark,BG));page.setPadding(dp(12),dp(4),dp(12),dp(4));
        for(View view:new View[]{header,chip,title,subtitle,power,exitLocation,duration,connection,stats,profileStatus})detach(view);
        page.addView(header,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout body=row();body.setGravity(Gravity.CENTER_VERTICAL);page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout control=column();control.setGravity(Gravity.CENTER);LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-1,0.42f);left.setMarginEnd(dp(16));body.addView(control,left);
        status.setTextSize(10);status.setPadding(dp(12),dp(6),dp(12),dp(6));status.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(28)));control.addView(chip,new LinearLayout.LayoutParams(-1,dp(28)));
        power.setMinimumHeight(0);control.addView(power,new LinearLayout.LayoutParams(-1,0,1));
        duration.setTextSize(10);duration.setMinLines(1);duration.setMaxLines(2);duration.setEllipsize(android.text.TextUtils.TruncateAt.END);reserveSlot(control,duration,28);
        LinearLayout details=column();details.setGravity(Gravity.BOTTOM);body.addView(details,new LinearLayout.LayoutParams(0,-1,0.58f));
        title.setVisibility(View.GONE);details.addView(title);
        subtitle.setTextSize(11);subtitle.setMinLines(1);subtitle.setMaxLines(2);subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);subtitle.setGravity(Gravity.START);LinearLayout.LayoutParams sub=new LinearLayout.LayoutParams(-1,dp(30));sub.topMargin=dp(3);FrameLayout setupSlot=new FrameLayout(this);setupSlot.addView(subtitle,new FrameLayout.LayoutParams(-1,-1));details.addView(setupSlot,sub);
        exitLocation.setTextSize(10);exitLocation.setMaxLines(2);exitLocation.setPadding(0,0,0,0);exitLocation.setGravity(Gravity.START);reserveSlot(details,exitLocation,30);
        connection.setPadding(dp(16),dp(8),dp(16),dp(8));route.setSingleLine(true);route.setEllipsize(android.text.TextUtils.TruncateAt.END);networkLabel.setTextSize(13);networkLabel.setIncludeFontPadding(false);route.setIncludeFontPadding(false);details.addView(connection,new LinearLayout.LayoutParams(-1,dp(48)));
        for(int i=0;i<stats.getChildCount();i++)if(stats.getChildAt(i) instanceof LinearLayout)stats.getChildAt(i).setPadding(dp(16),dp(8),dp(16),dp(8));
        download.setTextSize(16);upload.setTextSize(16);LinearLayout.LayoutParams counters=new LinearLayout.LayoutParams(-1,dp(58));counters.topMargin=dp(6);details.addView(stats,counters);
        profileStatus.setTextSize(10);profileStatus.setSingleLine(true);profileStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);profileStatus.setPadding(0,dp(4),0,0);reserveSlot(details,profileStatus,19);

        applyPageInsets(page);
        page.addView(navigationBar("Home",null));setContentView(page);page.requestApplyInsets();
    }
    private TextView stat(LinearLayout parent,String label,int icon) {
        LinearLayout card=column();card.setPadding(dp(14),dp(12),dp(14),dp(12));card.setBackground(vipCardSurface(false));card.setElevation(0);card.setTooltipText("VPN traffic this session");LinearLayout heading=row();ImageView arrow=new ImageView(this);arrow.setImageResource(icon);arrow.setImageTintList(android.content.res.ColorStateList.valueOf(MUTED));arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(14),dp(14));size.setMarginEnd(dp(6));heading.addView(arrow,size);heading.addView(text(label,10,MUTED,true));card.addView(heading);gap(card,6);
        TextView value=text("0 B",20,TEXT,true);value.setSingleLine(true);card.addView(value);parent.addView(card,new LinearLayout.LayoutParams(0,-2,1));return value;
    }
    private void connectionSummary(VpnController.Status state,boolean busy,boolean dns,long rx,long tx,String stage){
        boolean up=state==VpnController.Status.CONNECTED;power.state(up,busy);download.setText(dns?"—":bytes(rx));upload.setText(dns?"—":bytes(tx));download.setContentDescription("Download "+download.getText());upload.setContentDescription("Upload "+upload.getText());status.setText("●  "+ConnectionUi.status(state,provisioning));status.setTextColor(up?GREEN:busy?(dark?0xFF7DB8FF:0xFF2563EB):(dark?0xFFFFA0A8:0xFFB54752));title.setVisibility(View.GONE);subtitle.setText(busy?stage:"");subtitle.setVisibility(busy?View.VISIBLE:View.INVISIBLE);
    }
    private void showConnectionError(){
        boolean privateServer=vpn.psiphonMode()||vpn.vipMode()||vpn.privateOutlineMode()||vpn.privateOpenVpnMode();connectionError.observe(vpn.status,ConnectionUi.error(vpn.message,privateServer));
        if(vpn.status!=VpnController.Status.ERROR){if(connectionErrorDialog!=null)connectionErrorDialog.dismiss();return;}
        if(!resumed||!hasWindowFocus()||isFinishing()||isDestroyed()||connectionErrorDialog!=null)return;String message=connectionError.take(true);if(message==null)return;
        connectionErrorDialog=ConnectionErrorDialog.create(this,dark,message);connectionErrorDialog.setOnDismissListener(d->connectionErrorDialog=null);connectionErrorDialog.show();
    }
    @Override protected void onResume(){super.onResume();resumed=true;NativeVpnIpc.observe(this,true);lastUiLease=SystemClock.elapsedRealtime();vpn.refreshRemote();handler.removeCallbacks(refresh);handler.post(refresh);if(pendingInstall!=null&&getPackageManager().canRequestPackageInstalls())installPendingUpdate();}
    @Override protected void onPause(){pageTransition.cancel();syncNavigationSelection();resumed=false;if(connectionErrorDialog!=null)connectionErrorDialog.dismiss();if(speedTestDialog!=null){speedTestDialog.close();speedTestDialog=null;}handler.removeCallbacks(refresh);NativeVpnIpc.observe(this,false);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);super.onPause();}
    @Override protected void onDestroy(){pageTransition.cancel();if(connectionErrorDialog!=null)connectionErrorDialog.dismiss();networkSelection.clear();if(speedTestDialog!=null)speedTestDialog.close();retirePicker();io.shutdown();super.onDestroy();}
    private void render() {
        vpn.checkRemote();rememberRecentNetwork(false);refreshConnectionLog();showConnectionError();
        networkSelection.complete(vpn.status==VpnController.Status.IDLE);
        if(vpn.status==VpnController.Status.ERROR)networkSelection.clear();
        renderVipBadge();checkVipFile();renderIsp(false);
        boolean up=vpn.status==VpnController.Status.CONNECTED, busy=vpn.busy()||provisioning;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        exitLocation.setVisibility(up?View.VISIBLE:View.INVISIBLE);
        exitLocation.setText(up ? vpn.exitLocation + (vpn.psiphonMode()||vpn.vipMode()||vpn.privateOutlineMode()||vpn.privateOpenVpnMode()||vpn.exitIp.isEmpty()?"":"\nVPN IP · "+vpn.exitIp) : "");
        connectionSummary(vpn.status,busy,vpn.dnsMode(),vpn.rx,vpn.tx,vpn.vipMode()||vpn.privateOutlineMode()||vpn.privateOpenVpnMode()?hideVipAddress(vpn.message):vpn.message);
        duration.setText(up ? "CONNECTED FOR  " + elapsed(SystemClock.elapsedRealtime()-vpn.connectedAt) : busy ? !vpn.freeMode()&&vpn.store.needsDeviceProfile()?"First setup takes longer. Later connections reuse your profile.":"Keep K VPN open while connecting" : "");
        duration.setVisibility(up||busy?View.VISIBLE:View.INVISIBLE);
        if(vpn.vipMode())subtitle.setText(hideVipAddress(subtitle.getText().toString()));
        networkLabel.setText(vpn.psiphonMode()?"VIP · Psiphon  ›":vpn.privateOpenVpnMode()?"VIP · OpenVPN UDP  ›":vpn.autoMode()?"Auto · WARP → REALITY  ›":vpn.lightwayMode()?"VIP · Lightway  ›":vpn.vipMode()?"VIP · Private server  ›":vpn.dnsMode()?"1.1.1.1 · DNS only  ›":vpn.torMode()?"Tor · Automatic circuit  ›":vpn.vlessMode()?(vpn.publicVlessMode()?(vpn.vlessCountry().equals("AUTO")?"Auto":ExitCountry.label(vpn.vlessCountry()))+" · REALITY  ›":"VLESS + REALITY  ›"):vpn.outlineMode()?(vpn.privateTrojanMode()?"VIP · Trojan  ›":vpn.privateOutlineMode()?"VIP · Outline  ›":"Shadowsocks · VPNBook  ›"):vpn.freeMode()?(vpn.freeAuto()?"Auto · Best available":ExitCountry.label(vpn.freeCountry()))+"  ›":"WARP network  ›");
        route.setText(up||vpn.busy() ? vpn.endpoint : vpn.psiphonMode()?"Private VPS · TCP & DNS":vpn.privateOpenVpnMode()?(vpn.managedUdpMode()?"Managed UDP · Device locked":"Private certificate · UDP"):vpn.autoMode()?"WARP first · public REALITY fallback":vpn.lightwayMode()?"Lightway · Managed TCP · Device locked":vpn.vipMode()?"Private server · Device locked":vpn.dnsMode()?"Cloudflare · DNS over HTTPS":vpn.torMode()?"Free Tor network · TCP only":vpn.vlessMode()?(vpn.publicVlessMode()?"Public servers · REALITY":"Imported server · REALITY"):vpn.outlineMode()?(vpn.privateTrojanMode()?"Private server · Trojan TLS":vpn.privateOutlineMode()?"Private server · Shadowsocks":"VPNBook · Shadowsocks"):vpn.freeMode()?"OpenVPN · "+vpn.gateTransport().label():"Automatic route · WireGuard");
        profileStatus.setVisibility(vpn.vipMode()||vpn.psiphonMode()?View.INVISIBLE:View.VISIBLE);
        profileStatus.setText(vpn.privateOpenVpnMode()?(vpn.managedUdpMode()?"Device locked · Managed expiry & allowance":"Private OpenVPN UDP · encrypted profile"):vpn.autoMode()?(up?(vpn.autoUsingReality?"Auto · REALITY fallback active":"Auto · WARP active"):"WARP first · REALITY if unavailable"):vpn.vipMode()?"":vpn.dnsMode()?"DNS only · Private DNS / app DNS may bypass this":vpn.torMode()?(vpn.usingWarpTransport?"Tor · WARP transport · experimental":"Tor · volunteer network · experimental"):vpn.vlessMode()?(vpn.publicVlessMode()?"Public directory · availability varies":"Imported key · encrypted on this device"):vpn.outlineMode()?(vpn.privateTrojanMode()?"Imported Trojan · encrypted on this device":vpn.privateOutlineMode()?"Imported Outline · encrypted on this device":vpn.usingWarpTransport?"VPNBook · WARP transport":"VPNBook · free personal service"):vpn.freeMode()?(vpn.usingWarpTransport?"VPN Gate · WARP transport":"VPN Gate · volunteer servers"):vpn.store.usingDefault() ? vpn.store.hasPersonalDefault()?"✓  Built-in Free WARP · personal profile":"✓  Built-in Free WARP · ready" : "✓  Imported configuration · active");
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
        if(vpn.autoMode()&&!getSharedPreferences("settings",0).getBoolean("auto_terms_accepted",false)){autoConsent();return;}
        if(vpn.autoMode()){requestConnection();return;}
        if(vpn.psiphonMode()){if(!getSharedPreferences("settings",0).getBoolean("psiphon_terms",false)){psiphonConsent();return;}requestConnection();return;}
        if(vpn.privateOpenVpnMode()){if(!getSharedPreferences("settings",0).getBoolean("private_openvpn_terms",false)){privateOpenVpnConsent();return;}requestConnection();return;}
        if(vpn.dnsMode()){requestConnection();return;}
        if(vpn.torMode()){if(!getSharedPreferences("settings",0).getBoolean("tor_terms_accepted",false)){torConsent();return;}requestConnection();return;}
        if(vpn.vlessMode()){if(vpn.publicVlessMode()){if(!getSharedPreferences("settings",0).getBoolean("vless_public_terms",false)){publicVlessConsent();return;}requestConnection();return;}if(!getSharedPreferences("settings",0).getBoolean("vless_terms_accepted",false)){vlessConsent();return;}requestConnection();return;}
        if(vpn.privateOutlineMode()){requestConnection();return;}
        if(vpn.outlineMode()){if(!getSharedPreferences("settings",0).getBoolean("outline_terms_accepted",false)){outlineConsent();return;}requestConnection();return;}
        if(vpn.freeMode()){if(!getSharedPreferences("settings",0).getBoolean("free_terms_accepted",false)){freeConsent();return;}requestConnection();return;}
        if(vpn.store.usingDefault()&&!getSharedPreferences("settings",0).getBoolean("warp_terms_accepted",false)){readyDialog();return;}
        if(!vpn.store.exists()){profileMenu();return;}
        requestConnection();
    }
    private void psiphonConsent(){glassDialogs().setTitle(vpn.managedPsiphonMode()?"Managed Psiphon connection":"Private Psiphon connection").setMessage(vpn.managedPsiphonMode()?"Managed Psiphon uses this installation’s device certificate. The administrator controls expiry, combined upload/download allowance, enable/disable and device reset. TCP and DNS are tunneled; other UDP is blocked. Use HTTPS. Existing profiles are kept. Connect?":"This profile connects to your own private Psiphon server, not the public Psiphon network. Server operators can see connection metadata and unencrypted traffic; use HTTPS. This initial mode tunnels TCP and DNS; other UDP is blocked, so some calls and games may not work. This imported profile has no Manager device lock, expiry or data allowance. K VPN verifies the private exit before Connected. Existing profiles are kept.").setNegativeButton("Cancel",null).setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("psiphon_terms",true).apply();requestConnection();}).show();}
    private void savePsiphon(String value)throws Exception{PsiphonProfile.parse(value);new ProfileStore(this,"psiphon_private").save(value);getSharedPreferences("settings",0).edit().putBoolean("psiphon_terms",false).apply();notice("Psiphon profile saved","Choose VIP → Use Psiphon to connect. Your other profiles were kept.");}
    private void selectManagedPsiphon(){getSharedPreferences("settings",0).edit().putBoolean("psiphon_mode",true).putBoolean("psiphon_managed",true).putBoolean("psiphon_terms",false).putBoolean("free_vpn",true).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("vless_mode",false).putBoolean("outline_mode",false).putBoolean("private_openvpn",false).putBoolean("managed_openvpn",false).putBoolean("vip_mode",false).putBoolean("lightway_mode",false).apply();}
    private void importManagedPsiphon(String prefill){
        if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a Psiphon key.");return;}
        EditText field=new EditText(this);field.setInputType(129);field.setSingleLine(false);field.setMaxLines(5);field.setHint("kvip://…");field.setText(prefill);field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8192)});
        AlertDialog prompt=glassDialogs().setTitle("Import Psiphon key").setView(field).setPositiveButton("Import",null).setNeutralButton("Scan QR",null).setNegativeButton("Cancel",null).create();onGlassDialogShow(prompt,x->{prompt.getButton(-3).setOnClickListener(v->{prompt.dismiss();psiphonScanning=true;udpScanning=false;lightwayScanning=false;scanVipQr();});prompt.getButton(-1).setOnClickListener(v->{String key=field.getText().toString().trim();prompt.getButton(-1).setEnabled(false);io.execute(()->{try{new com.kvpn.vip.DeviceVip(this,"device-psiphon").activate(key,"client",null);runOnUiThread(()->{field.getText().clear();prompt.dismiss();selectManagedPsiphon();render();notice("Psiphon key ready","Device activation saved. Open VIP → Managed Psiphon to connect.");});}catch(Exception e){runOnUiThread(()->{prompt.getButton(-1).setEnabled(true);field.setError("Activation failed. Check the key, device lock and expiry in Manager.");});}});});});prompt.show();prompt.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void importPsiphon(){if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a private profile.");return;}EditText input=new EditText(this);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);input.setHint("Paste private Psiphon profile");input.setMinLines(3);input.setMaxLines(6);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(131072)});AlertDialog entry=glassDialogs().setTitle("Import Psiphon profile").setView(input).setNegativeButton("Cancel",null).setNeutralButton("Choose file",(d,w)->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),208)).setPositiveButton("Import",null).create();onGlassDialogShow(entry,d->{SoftGlassDrawable.dialog(entry,dark,getResources().getDisplayMetrics().density);entry.getButton(-1).setOnClickListener(v->{try{String value=input.getText().toString();PsiphonProfile.parse(value);entry.dismiss();input.getText().clear();savePsiphon(value);}catch(Exception error){input.setError("Use a private Psiphon profile from your administrator.");}});});entry.show();entry.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
    private void importPsiphonUri(Uri uri){try(InputStream in=getContentResolver().openInputStream(uri)){savePsiphon(new String(Streams.read(in,131072),StandardCharsets.UTF_8));}catch(Exception error){notice("Profile not imported","Use a private Psiphon profile from your administrator. Existing profiles were kept.");}}
    private void privateOpenVpnConsent(){glassDialogs().setTitle("VIP · OpenVPN UDP")
        .setMessage(vpn.managedUdpMode()?"Managed OpenVPN UDP uses this installation’s device identity. Your administrator controls expiry, combined upload/download allowance, disable and device reset. Periodic authorization is required. UDP traffic goes directly to the private server. IPv4-only; IPv6 is blocked inside the VPN. Use HTTPS. Connect?":"Connect using the private certificate profile supplied by your administrator. The profile is encrypted on this device. Its private key can be copied to another device; this mode has no managed device lock or allowance. Your administrator can revoke the client certificate. UDP must be allowed by your network. The client verifies the CA and server name and requires the expected server exit before Connected. IPv4-only; IPv6 is blocked inside the VPN. Server operators can see connection metadata and unencrypted traffic; use HTTPS.")
        .setNegativeButton("Cancel",null).setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("private_openvpn_terms",true).apply();requestConnection();}).show();}
    private void importPrivateOpenVpn(){
        if(provisioning||vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a private OpenVPN profile.");return;}
        glassDialogs().setTitle("Import OpenVPN UDP profile").setItems(new String[]{"Choose .ovpn file","Paste .ovpn profile"},(d,which)->{
            if(which==0){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),207);return;}
            EditText input=new EditText(this);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);input.setMinLines(6);input.setMaxLines(10);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(65536)});
            AlertDialog entry=glassDialogs().setTitle("Paste private .ovpn").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Import",null).create();onGlassDialogShow(entry,v->entry.getButton(-1).setOnClickListener(w->{try{savePrivateOpenVpn(input.getText().toString());input.getText().clear();entry.dismiss();notice("Profile saved","Choose Use OpenVPN UDP on the VIP page. Your existing profiles were kept.");}catch(Exception error){input.setError("Use a compatible private UDP .ovpn profile.");}}));entry.show();entry.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }).show();
    }
    private void savePrivateOpenVpn(String profile)throws Exception{PrivateOpenVpnProfile.parse(profile);new ProfileStore(this,"openvpn_private").save(profile);getSharedPreferences("settings",0).edit().putBoolean("private_openvpn_terms",false).apply();}
    private void importPrivateOpenVpnUri(Uri uri){
        if(provisioning||vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a private OpenVPN profile.");return;}
        provisioning=true;render();io.execute(()->{boolean saved=false;try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();byte[] bytes=Streams.read(in,65537);if(bytes.length>65536)throw new IOException();savePrivateOpenVpn(new String(bytes,StandardCharsets.UTF_8));saved=true;}catch(Exception ignored){}boolean success=saved;runOnUiThread(()->{provisioning=false;render();notice(success?"Profile saved":"Import failed",success?"Choose Use OpenVPN UDP on the VIP page. Your existing profiles were kept.":"Use a compatible private UDP .ovpn file smaller than 64 KB.");});});
    }
    private void autoConsent(){glassDialogs().setTitle("Auto · WARP → REALITY")
        .setMessage("Auto first tries WARP using your saved profile or device setup. If WARP cannot be verified, it removes that tunnel and tries public VLESS + REALITY servers from the existing Au1rxx directory, using your last REALITY country selection (or SG, JP and HK in Auto). Their operators and logging policies are unknown; use HTTPS. Country and availability are not guaranteed. The app shows WARP or REALITY as the actual connection. Disconnect cancels both attempts. Profiles and VIP keys are kept. This is connection-time fallback, not an always-on kill switch. By using WARP you accept Cloudflare's consumer terms and privacy policy.")
        .setNeutralButton("WARP terms",(d,w)->open("https://www.cloudflare.com/application/terms/"))
        .setNegativeButton("Cancel",null).setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("auto_terms_accepted",true).putBoolean("warp_terms_accepted",true).putBoolean("vless_public_terms",true).apply();requestConnection();}).show();}
    private void readyDialog(){
        glassDialogs().setTitle("Connect with Free WARP")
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
        vpn.connectRemoteFree();
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==101){if(result==RESULT_OK)startConnection();else notice("VPN permission needed","K VPN can only connect after you approve Android's VPN connection request.");}
        if(code==202 && result==RESULT_OK && data!=null && data.getData()!=null)importUri(data.getData());
        if(code==205 && result==RESULT_OK && data!=null && data.getData()!=null)importVipUri(data.getData());
        if(code==208&&result==RESULT_OK&&data!=null&&data.getData()!=null)importPsiphonUri(data.getData());
        if(code==207&&result==RESULT_OK&&data!=null&&data.getData()!=null)importPrivateOpenVpnUri(data.getData());
        if(code==206){String scanned=result==RESULT_OK&&data!=null?data.getStringExtra(com.google.zxing.client.android.Intents.Scan.RESULT):null;
            if(scanned==null){lightwayScanning=false;udpScanning=false;psiphonScanning=false;vipPage();return;}
            boolean scanningPsiphon=psiphonScanning;psiphonScanning=false;boolean scanningUdp=udpScanning;udpScanning=false;boolean scanningLightway=lightwayScanning;lightwayScanning=false;try{String value=VipQrPayload.parse(scanned);if(scanningPsiphon)importManagedPsiphon(value);else if(scanningUdp)importManagedUdp(value);else if(scanningLightway)showLightwayImport(value);else showVipImport(value);}catch(Exception error){notice("Not a VIP QR code","Scan a private kvip:// activation key supplied by your K VPN administrator. Your existing profile was kept.");}
        }
    }
    private void freeConsent(){glassDialogs().setTitle("Free VPN · privacy")
        .setMessage("Free VPN uses VPN Gate volunteer servers. Countries, speed and availability vary. VPN Gate retains connection logs for 3 months or more; volunteer servers retain packet-header logs for at least 2 weeks. Your source IP and connection details may be recorded. This is not a no-logs service. If you already accepted and set up WARP, your personal WARP profile may carry the community connection on blocked networks. Selected country is the server directory location; IP geolocation may differ. Country lookup uses ipwho.is through the VPN.")
        .setNeutralButton("Read policy",(d,w)->open("https://www.vpngate.net/en/about_abuse.aspx")).setNegativeButton("Cancel",null)
        .setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("free_terms_accepted",true).apply();requestConnection();}).show();}
    private String hideVipAddress(String value){
        if(value==null)return "";String host=vipAccount==null?"":vipAccount.optString("host","");
        if(!host.isEmpty())value=value.replace(host,"[hidden]");
        return value.replaceAll("(?<![\\d.])(?:\\d{1,3}\\.){3}\\d{1,3}(?![\\d.])","[hidden]");
    }
    private org.json.JSONObject psiBadgeCache;private long psiBadgeTime=-1;private org.json.JSONObject lightwayAccount;private boolean lightwayLoading,lightwayScanning,udpScanning,psiphonScanning;private long lightwayFileTime=-1;private Runnable lightwayPageRender;
    private String vipState(){
        return vipState(vipAccount);}
    private String vipState(org.json.JSONObject account){
        if(account==null)return "Free";
        org.json.JSONObject k=account.optJSONObject("license");if(k==null)return "Unavailable";
        String state=k.optString("status","unavailable");
        if(!k.optBoolean("enabled",true))return "Disabled";
        long expiry=k.optLong("expires",0);if(expiry>0&&System.currentTimeMillis()/1000>=expiry)return "Expired";
        if(!k.isNull("quota")&&k.optLong("up")+k.optLong("down")>=k.optLong("quota"))return "Data limit reached";
        return "active".equals(state)?"Active":state.replace('_',' ');
    }
    private void renderVipBadge(){
        if(vipBadge==null)return;if(!udpAccountLoaded){udpAccountLoaded=true;try{udpAccount=new com.kvpn.vip.DeviceVip(this,"device-openvpn").load();}catch(Exception ignored){}}if(vpn.managedPsiphonMode()){long psiTime=new File(getNoBackupFilesDir(),"device-psiphon.enc").lastModified();if(psiTime!=psiBadgeTime){psiBadgeTime=psiTime;try{psiBadgeCache=new com.kvpn.vip.DeviceVip(this,"device-psiphon").load();}catch(Exception ignored){psiBadgeCache=null;}}}String badgeState=vpn.managedPsiphonMode()?vipState(psiBadgeCache):vpn.psiphonMode()?"Private profile":vipState(vpn.managedUdpMode()?udpAccount:vpn.lightwayMode()?lightwayAccount:vipAccount);boolean active=vpn.psiphonMode()||"Active".equals(badgeState);int accent=active?(dark?0xFFF5C467:0xFFA36308):MUTED;
        vipBadgeIcon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));vipBadgeText.setTextColor(accent);vipBadge.setContentDescription("VIP Private Server · "+badgeState);vipBadge.setTooltipText("VIP access: "+badgeState+" · Open private server");
    }
    private void checkVipFile(){long lightTime=new File(getNoBackupFilesDir(),"device-lightway.enc").lastModified();if(lightTime!=lightwayFileTime&&!lightwayLoading)loadLightwayDetails(false);long time=new File(getNoBackupFilesDir(),"device-vip.enc").lastModified();if(time!=vipFileTime&&!vipLoading)loadVipDetails(false);}
    private void loadVipDetails(boolean remote){
        if(vipLoading){if(remote)vipRefreshQueued=true;return;}vipLoading=true;if(vipPageRender!=null)vipPageRender.run();
        io.execute(()->{org.json.JSONObject data=null;String problem=null;try{com.kvpn.vip.DeviceVip identity=new com.kvpn.vip.DeviceVip(this);if(identity.exists())data=remote?identity.refresh(null):identity.load();}
            catch(Exception e){problem=e instanceof com.kvpn.vip.DeviceVip.ApiException&&((com.kvpn.vip.DeviceVip.ApiException)e).status==403?"This device access was revoked. Ask your administrator to reset it.":"Could not refresh. Showing saved details.";try{data=new com.kvpn.vip.DeviceVip(this).load();if(e instanceof com.kvpn.vip.DeviceVip.ApiException&&((com.kvpn.vip.DeviceVip.ApiException)e).status==403){data.getJSONObject("license").put("status","revoked").put("enabled",false);new com.kvpn.vip.DeviceVip(this).save(data);}}catch(Exception ignored){}}
            org.json.JSONObject result=data;String error=problem;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;vipLoading=false;vipAccount=result;vipFileTime=new File(getNoBackupFilesDir(),"device-vip.enc").lastModified();renderVipBadge();if(vipPageRender!=null)vipPageRender.run();if(remote&&error!=null)android.widget.Toast.makeText(this,error,android.widget.Toast.LENGTH_LONG).show();if(vipRefreshQueued){vipRefreshQueued=false;loadVipDetails(true);}});});
    }
    private void loadLightwayDetails(boolean remote){
        if(lightwayLoading)return;lightwayLoading=true;io.execute(()->{org.json.JSONObject result=null;try{com.kvpn.vip.DeviceVip identity=new com.kvpn.vip.DeviceVip(this,"device-lightway");if(identity.exists())result=remote?identity.refresh(null):identity.load();}catch(Exception error){try{result=new com.kvpn.vip.DeviceVip(this,"device-lightway").load();if(error instanceof com.kvpn.vip.DeviceVip.ApiException&&((com.kvpn.vip.DeviceVip.ApiException)error).status==403){result.getJSONObject("license").put("enabled",false).put("status","revoked");new com.kvpn.vip.DeviceVip(this,"device-lightway").save(result);}}catch(Exception ignored){}}org.json.JSONObject saved=result;runOnUiThread(()->{lightwayLoading=false;lightwayAccount=saved;lightwayFileTime=new File(getNoBackupFilesDir(),"device-lightway.enc").lastModified();renderVipBadge();if(lightwayPageRender!=null)lightwayPageRender.run();});});
    }
    private void showLightwayImport(String prefill){
        if(provisioning||vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a Lightway key.");return;}
        LinearLayout form=column();form.setPadding(dp(20),dp(8),dp(20),dp(8));form.addView(text("Paste a Lightway activation from Manager. One key is locked to one installation.",12,MUTED,false));EditText field=new EditText(this);field.setSingleLine(false);field.setInputType(129);field.setHint("kvip://…");field.setText(prefill);field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);form.addView(field,new LinearLayout.LayoutParams(-1,dp(100)));
        AlertDialog prompt=glassDialogs().setTitle("Import Lightway key").setView(form).setPositiveButton("Import",null).setNeutralButton("Scan QR",null).setNegativeButton("Cancel",null).create();onGlassDialogShow(prompt,d->{prompt.getButton(-3).setOnClickListener(v->{prompt.dismiss();lightwayScanning=true;scanVipQr();});prompt.getButton(-1).setOnClickListener(v->{String key=field.getText().toString().trim();try{VipQrPayload.parse(key);}catch(Exception invalid){field.setError("Use a kvip:// Lightway activation key.");return;}prompt.getButton(-1).setEnabled(false);io.execute(()->{try{new com.kvpn.vip.DeviceVip(this,"device-lightway").activate(key,"client",null);runOnUiThread(()->{field.getText().clear();prompt.dismiss();selectVip();getSharedPreferences("settings",0).edit().putBoolean("lightway_mode",true).apply();loadLightwayDetails(false);render();});}catch(Exception error){runOnUiThread(()->{prompt.getButton(-1).setEnabled(true);field.setError("Activation failed. Check the key, expiry and device lock in Manager.");});}});});});prompt.show();SoftGlassDrawable.dialog(prompt,dark,getResources().getDisplayMetrics().density);prompt.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }
    private org.json.JSONObject udpAccount;private boolean udpAccountLoaded;
    private void selectManagedUdp(){chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("free_vpn",true).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("vless_mode",false).putBoolean("outline_mode",false).putBoolean("private_openvpn",true).putBoolean("managed_openvpn",true).apply();render();});}
    private void importManagedUdp(){importManagedUdp("");}
    private void importManagedUdp(String prefill){
        if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a key.");return;}
        EditText field=new EditText(this);field.setSingleLine(true);field.setInputType(129);field.setHint("kvip:// activation key");field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8192)});field.setText(prefill);field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        AlertDialog prompt=glassDialogs().setTitle("Import OpenVPN UDP key").setView(field).setPositiveButton("Import",null).setNeutralButton("Scan QR",null).setNegativeButton("Cancel",null).create();onGlassDialogShow(prompt,x->{prompt.getButton(-3).setOnClickListener(v->{prompt.dismiss();udpScanning=true;lightwayScanning=false;scanVipQr();});prompt.getButton(-1).setOnClickListener(v->{String key=field.getText().toString().trim();prompt.getButton(-1).setEnabled(false);io.execute(()->{try{org.json.JSONObject a=new com.kvpn.vip.DeviceVip(this,"device-openvpn").activate(key,"client",null);runOnUiThread(()->{udpAccount=a;getSharedPreferences("settings",0).edit().putBoolean("private_openvpn_terms",false).apply();field.getText().clear();prompt.dismiss();selectManagedUdp();notice("OpenVPN UDP key ready","Device activation saved. Open VIP → Managed OpenVPN UDP to connect.");});}catch(Exception e){runOnUiThread(()->{prompt.getButton(-1).setEnabled(true);field.setError("Activation failed. Check key, device lock and expiry in Manager.");});}});});});prompt.show();prompt.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void vipPage(){
        if(networkPicker!=null&&networkPicker.isShowing())return;settingsPageShowing=false;vipPageShowing=true;outlinePickerShowing=false;
        LinearLayout panel=column();panel.setBackground(new NetworkBackdrop(this,dark,BG));Dialog dialog=newInlinePage();dialog.setContentView(panel);networkPicker=dialog;
        LinearLayout heading=row();ImageButton back=iconButton(R.drawable.ic_arrow_back,"Back from VIP Private Server");back.setOnClickListener(v->navigatePage("Home",dialog));heading.addView(back,new LinearLayout.LayoutParams(dp(44),dp(48)));heading.addView(text("VIP Private Server",18,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));panel.addView(heading);
        ScrollView scroll=new ScrollView(this);LinearLayout body=column();body.setPadding(dp(8),dp(16),dp(8),dp(16));scroll.addView(body);panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        ImageView crown=new ImageView(this);crown.setImageResource(R.drawable.ic_network_vip);crown.setImageTintList(android.content.res.ColorStateList.valueOf(dark?0xFFF5C467:0xFFA36308));LinearLayout.LayoutParams crownSize=new LinearLayout.LayoutParams(dp(44),dp(44));crownSize.gravity=Gravity.CENTER_HORIZONTAL;body.addView(crown,crownSize);gap(body,12);
        TextView access=text("",21,TEXT,true);center(access);body.addView(access);gap(body,16);
        TextView details=text("",14,MUTED,false);details.setLineSpacing(dp(5),1);details.setPadding(dp(18),dp(16),dp(18),dp(16));details.setBackground(glass(26,false));body.addView(details,new LinearLayout.LayoutParams(-1,-2));gap(body,16);
        Button use=new Button(this);use.setText("Use VIP server");use.setAllCaps(false);body.addView(use,new LinearLayout.LayoutParams(-1,dp(48)));use.setOnClickListener(v->{if(vpn.busy()){notice("Disconnect first","Disconnect before selecting your private server.");return;}chooseNetwork(()->{selectVip();dialog.dismiss();render();});});gap(body,8);
        Button importKey=new Button(this);importKey.setText("Import VIP key");importKey.setAllCaps(false);body.addView(importKey,new LinearLayout.LayoutParams(-1,dp(48)));importKey.setOnClickListener(v->{if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a VIP key.");return;}importVlessKey(dialog,true);});gap(body,8);
        Button refreshKey=new Button(this);refreshKey.setText("Refresh access");refreshKey.setAllCaps(false);body.addView(refreshKey,new LinearLayout.LayoutParams(-1,dp(48)));refreshKey.setOnClickListener(v->loadVipDetails(true));
        gap(body,16);TextView outlineTitle=text("Outline · Private server",16,TEXT,true);body.addView(outlineTitle);gap(body,8);
        TextView outlineHelp=text("Import an ss:// key from VIP Manager or your administrator. Outline keys have no device lock; the server controls expiry and data limits.",12,MUTED,false);body.addView(outlineHelp);gap(body,8);
        Button outlineImport=new Button(this);outlineImport.setText("Import Outline key");outlineImport.setAllCaps(false);body.addView(outlineImport,new LinearLayout.LayoutParams(-1,dp(48)));outlineImport.setOnClickListener(v->{if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing an Outline key.");return;}android.widget.EditText input=new android.widget.EditText(this);input.setInputType(129);input.setSingleLine(false);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2048)});android.app.AlertDialog entry=new android.app.AlertDialog.Builder(this).setTitle("Import private Outline key").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Import",null).create();onGlassDialogShow(entry,d->entry.getButton(-1).setOnClickListener(w->{try{String key=input.getText().toString().trim();OutlineServer.parsePrivate(key);new ProfileStore(this,"outline_private").save(key);input.getText().clear();entry.dismiss();notice("Outline key saved","Choose Use Outline server to connect. The key is encrypted on this device.");}catch(Exception e){input.setError("Use a supported ss:// key from your administrator");}}));entry.show();entry.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);});
        Button outlineUse=new Button(this);outlineUse.setText("Use Outline server");outlineUse.setAllCaps(false);body.addView(outlineUse,new LinearLayout.LayoutParams(-1,dp(48)));outlineUse.setOnClickListener(v->{if(vpn.busy()){notice("Disconnect first","Disconnect before choosing Outline.");return;}try{OutlineServer.parsePrivate(new ProfileStore(this,"outline_private").load());chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("free_vpn",true).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("vless_mode",false).putBoolean("outline_mode",true).putString("outline_server","PRIVATE").apply();dialog.dismiss();render();});}catch(Exception e){notice("Import Outline key","Import your private ss:// key first.");}});
        gap(body,16);TextView trojanTitle=text("Trojan · Private server",16,TEXT,true);body.addView(trojanTitle);gap(body,8);
        TextView trojanHelp=text("Import a trojan:// key from your Trojan server provider. Trojan keys have no device lock; the server controls expiry and data limits.",12,MUTED,false);body.addView(trojanHelp);gap(body,8);
        Button trojanImport=new Button(this);trojanImport.setText("Import Trojan key");trojanImport.setAllCaps(false);body.addView(trojanImport,new LinearLayout.LayoutParams(-1,dp(48)));trojanImport.setOnClickListener(v->{if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing an Trojan key.");return;}android.widget.EditText input=new android.widget.EditText(this);input.setInputType(129);input.setSingleLine(false);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2048)});android.app.AlertDialog entry=new android.app.AlertDialog.Builder(this).setTitle("Import private Trojan key").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Import",null).create();onGlassDialogShow(entry,d->entry.getButton(-1).setOnClickListener(w->{try{String key=input.getText().toString().trim();TrojanProfile.parse(key);new ProfileStore(this,"trojan_private").save(key);input.getText().clear();entry.dismiss();notice("Trojan key saved","Choose Use Trojan server to connect. The key is encrypted on this device.");}catch(Exception e){input.setError("Use a supported trojan:// key from your administrator");}}));entry.show();entry.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);});
        Button trojanUse=new Button(this);trojanUse.setText("Use Trojan server");trojanUse.setAllCaps(false);body.addView(trojanUse,new LinearLayout.LayoutParams(-1,dp(48)));trojanUse.setOnClickListener(v->{if(vpn.busy()){notice("Disconnect first","Disconnect before choosing Trojan.");return;}try{TrojanProfile.parse(new ProfileStore(this,"trojan_private").load());chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("free_vpn",true).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("vless_mode",false).putBoolean("outline_mode",true).putString("outline_server","TROJAN").apply();dialog.dismiss();render();});}catch(Exception e){notice("Import Trojan key","Import your private trojan:// key first.");}});
        gap(body,16);TextView help=text("Private family access · One key, one device\nYour administrator manages expiry and total data allowance.",12,MUTED,false);center(help);help.setLineSpacing(dp(4),1);body.addView(help);
        // Reuse the existing actions and bindings inside consistently spaced cards.
        for(View item:new View[]{crown,access,details,use,importKey,refreshKey,outlineImport,outlineUse,trojanImport,trojanUse})if(item.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)item.getParent()).removeView(item);
        body.removeAllViews();body.setPadding(dp(12),dp(6),dp(12),dp(12));
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout managedParent=body,privateParent=body;
        if(wide){LinearLayout columns=row();columns.setGravity(Gravity.TOP);managedParent=column();privateParent=column();LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1);left.setMarginEnd(dp(10));columns.addView(managedParent,left);columns.addView(privateParent,new LinearLayout.LayoutParams(0,-2,1));body.addView(columns);}
        LinearLayout managed=vipSection(managedParent,"Managed VIP","Device locked · Managed expiry & allowance",R.drawable.ic_network_vip);
        access.setTextSize(15);access.setGravity(Gravity.START);managed.addView(access);gap(managed,6);details.setTextSize(12);details.setLineSpacing(dp(2),1);details.setPadding(0,0,0,dp(8));details.setBackgroundColor(android.graphics.Color.TRANSPARENT);managed.addView(details);
        vipActionPair(managed,use,"Use VIP",importKey,"Import key");refreshKey.setTextSize(12);refreshKey.setBackgroundColor(android.graphics.Color.TRANSPARENT);refreshKey.setTextColor(MUTED);managed.addView(refreshKey,new LinearLayout.LayoutParams(-1,dp(34)));
        LinearLayout lightCard=vipSection(managedParent,"Lightway","Managed TCP · Device locked · Expiry & allowance",R.drawable.ic_network_lock);
        TextView lightDetails=text("",12,MUTED,false);lightDetails.setPadding(0,0,0,dp(8));lightCard.addView(lightDetails);
        Button lightUse=new Button(this),lightImport=new Button(this);lightUse.setText("Use Lightway server");lightImport.setText("Import Lightway key");lightUse.setAllCaps(false);lightImport.setAllCaps(false);vipActionPair(lightCard,lightUse,"Use Lightway",lightImport,"Import key");
        Button lightRefresh=new Button(this);lightRefresh.setText("Refresh Lightway access");lightRefresh.setAllCaps(false);lightRefresh.setTextSize(12);lightRefresh.setBackgroundColor(android.graphics.Color.TRANSPARENT);lightRefresh.setTextColor(MUTED);lightCard.addView(lightRefresh,new LinearLayout.LayoutParams(-1,dp(34)));
        lightUse.setOnClickListener(v->{if(vpn.busy()){notice("Disconnect first","Disconnect before selecting Lightway.");return;}if(!"Active".equals(vipState(lightwayAccount))){notice("Lightway key needed","Import a Lightway key created for this phone. A key bound to Windows cannot be reused.");return;}chooseNetwork(()->{selectVip();getSharedPreferences("settings",0).edit().putBoolean("lightway_mode",true).apply();dialog.dismiss();render();});});
        lightImport.setOnClickListener(v->{dialog.dismiss();showLightwayImport("");});lightRefresh.setOnClickListener(v->loadLightwayDetails(true));
        lightwayPageRender=()->{org.json.JSONObject key=lightwayAccount==null?null:lightwayAccount.optJSONObject("license");lightUse.setEnabled("Active".equals(vipState(lightwayAccount)));lightRefresh.setEnabled(lightwayAccount!=null&&!lightwayLoading);if(key==null)lightDetails.setText("Import a Lightway key from your VIP Manager.");else{long used=key.optLong("up")+key.optLong("down");lightDetails.setText(key.optString("name")+" · "+vipState(lightwayAccount)+"\nExpires  "+android.text.format.DateFormat.getMediumDateFormat(this).format(new java.util.Date(key.optLong("expires")*1000))+"\nUsed  "+vipBytes(used)+(key.isNull("quota")?" · Unlimited":" / "+vipBytes(key.optLong("quota"))));}};lightwayPageRender.run();loadLightwayDetails(true);
        LinearLayout outlineCard=vipSection(privateParent,"Outline","Shadowsocks · No device lock",R.drawable.ic_network_plane);vipActionPair(outlineCard,outlineUse,"Use Outline",outlineImport,"Import key");
        LinearLayout psiManaged=vipSection(managedParent,"Psiphon","Device locked · Managed expiry & allowance",R.drawable.ic_network_lock);TextView psiDetails=text("",12,MUTED,false);psiManaged.addView(psiDetails);Button psiManagedUse=new Button(this),psiKey=new Button(this);psiManagedUse.setText("Use managed Psiphon");psiKey.setText("Import Psiphon key");vipActionPair(psiManaged,psiManagedUse,"Use Psiphon",psiKey,"Import key");
        Runnable psiRender=()->{org.json.JSONObject a=null;try{a=new com.kvpn.vip.DeviceVip(this,"device-psiphon").load();}catch(Exception ignored){}org.json.JSONObject k=a==null?null:a.optJSONObject("license");psiManagedUse.setEnabled("Active".equals(vipState(a)));psiDetails.setText(k==null?"Import a Psiphon key from VIP Manager.":k.optString("name")+" · "+vipState(a)+"\nExpires  "+android.text.format.DateFormat.getMediumDateFormat(this).format(new java.util.Date(k.optLong("expires")*1000))+"\nUsed  "+vipBytes(k.optLong("up")+k.optLong("down"))+(k.isNull("quota")?" · Unlimited":" / "+vipBytes(k.optLong("quota"))));};psiRender.run();
        psiManagedUse.setOnClickListener(v->chooseNetwork(()->{selectManagedPsiphon();dialog.dismiss();render();}));psiKey.setOnClickListener(v->{dialog.dismiss();importManagedPsiphon("");});Button psiRefresh=new Button(this);psiRefresh.setText("Refresh access");psiRefresh.setBackgroundColor(android.graphics.Color.TRANSPARENT);psiRefresh.setTextColor(MUTED);psiManaged.addView(psiRefresh,new LinearLayout.LayoutParams(-1,dp(34)));psiRefresh.setOnClickListener(v->{psiRefresh.setEnabled(false);io.execute(()->{try{new com.kvpn.vip.DeviceVip(this,"device-psiphon").refresh(null);}catch(Exception ignored){}runOnUiThread(()->{psiRender.run();psiRefresh.setEnabled(true);});});});
        LinearLayout psiphonCard=vipSection(privateParent,"Psiphon profile","Private VPS · TCP & DNS · Imported profile",R.drawable.ic_network_lock);Button psiUse=new Button(this),psiImport=new Button(this);psiUse.setText("Use Psiphon");psiImport.setText("Import Psiphon profile");vipActionPair(psiphonCard,psiUse,"Use Psiphon",psiImport,"Import profile");psiUse.setOnClickListener(v->{try{PsiphonProfile.parse(new ProfileStore(this,"psiphon_private").load());chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("psiphon_managed",false).putBoolean("psiphon_mode",true).putBoolean("psiphon_terms",false).putBoolean("free_vpn",true).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("vless_mode",false).putBoolean("outline_mode",false).putBoolean("vip_mode",false).putBoolean("lightway_mode",false).apply();dialog.dismiss();render();});}catch(Exception error){notice("Import Psiphon profile","Import your private server profile first.");}});psiImport.setOnClickListener(v->{dialog.dismiss();importPsiphon();});
        LinearLayout trojanCard=vipSection(privateParent,"Trojan","TLS / TCP · No device lock",R.drawable.ic_network_lock);vipActionPair(trojanCard,trojanUse,"Use Trojan",trojanImport,"Import key");
        LinearLayout udpManaged=vipSection(managedParent,"OpenVPN UDP","Device locked · Managed expiry & allowance",R.drawable.ic_network_lock);
        TextView udpDetails=text("",12,MUTED,false);udpManaged.addView(udpDetails);Button udpManagedUse=new Button(this),udpManagedImport=new Button(this);udpManagedUse.setText("Use managed OpenVPN UDP");udpManagedImport.setText("Import OpenVPN UDP key");vipActionPair(udpManaged,udpManagedUse,"Use OpenVPN UDP",udpManagedImport,"Import key");
        Runnable udpRender=()->{org.json.JSONObject k=udpAccount==null?null:udpAccount.optJSONObject("license");udpManagedUse.setEnabled("Active".equals(vipState(udpAccount)));udpDetails.setText(k==null?"Import a key from VIP Manager → OpenVPN UDP.":k.optString("name")+" · "+vipState(udpAccount)+"\nExpires  "+android.text.format.DateFormat.getMediumDateFormat(this).format(new java.util.Date(k.optLong("expires")*1000))+"\nUsed  "+vipBytes(k.optLong("up")+k.optLong("down"))+(k.isNull("quota")?" · Unlimited":" / "+vipBytes(k.optLong("quota"))));};
        try{udpAccount=new com.kvpn.vip.DeviceVip(this,"device-openvpn").load();}catch(Exception ignored){}udpRender.run();
        udpManagedUse.setOnClickListener(v->{if("Active".equals(vipState(udpAccount))){selectManagedUdp();dialog.dismiss();}});udpManagedImport.setOnClickListener(v->{dialog.dismiss();importManagedUdp();});
        Button udpRefresh=new Button(this);udpRefresh.setText("Refresh access");udpRefresh.setAllCaps(false);udpRefresh.setBackgroundColor(android.graphics.Color.TRANSPARENT);udpRefresh.setTextColor(MUTED);udpManaged.addView(udpRefresh,new LinearLayout.LayoutParams(-1,dp(34)));udpRefresh.setOnClickListener(v->{udpRefresh.setEnabled(false);io.execute(()->{try{org.json.JSONObject a=new com.kvpn.vip.DeviceVip(this,"device-openvpn").refresh(null);runOnUiThread(()->{udpAccount=a;udpRender.run();});}catch(Exception e){runOnUiThread(()->notice("OpenVPN UDP","Could not refresh access. Check network and device authorization."));}finally{runOnUiThread(()->udpRefresh.setEnabled(true));}});});
        LinearLayout udpCard=vipSection(privateParent,"OpenVPN UDP profile","Private certificate · No device lock",R.drawable.ic_network_lock);Button udpUse=new Button(this),udpImport=new Button(this);udpUse.setText("Use OpenVPN UDP");udpImport.setText("Import .ovpn profile");vipActionPair(udpCard,udpUse,"Use OpenVPN UDP",udpImport,"Import profile");
        udpUse.setOnClickListener(v->{try{PrivateOpenVpnProfile.parse(new ProfileStore(this,"openvpn_private").load());chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("free_vpn",true).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("vless_mode",false).putBoolean("outline_mode",false).putBoolean("private_openvpn",true).apply();dialog.dismiss();render();});}catch(Exception error){notice("Import OpenVPN profile","Import a private UDP .ovpn profile from your administrator first.");}});udpImport.setOnClickListener(v->importPrivateOpenVpn());
        vipPageRender=()->{String state=vipState();refreshKey.setText(vipLoading?"Refreshing…":"Refresh access");access.setText(vipAccount==null?"No VIP access":"VIP · "+state);use.setVisibility(vipAccount==null?View.GONE:View.VISIBLE);use.setEnabled("Active".equals(state));refreshKey.setEnabled(vipAccount!=null&&!vipLoading);
            if(vipAccount==null)details.setText("Import the activation key supplied by your administrator to use your private server.");else{org.json.JSONObject k=vipAccount.optJSONObject("license");if(k!=null){long used=k.optLong("up")+k.optLong("down"),expiry=k.optLong("expires");String until=expiry>0?android.text.format.DateFormat.getMediumDateFormat(this).format(new java.util.Date(expiry*1000)):"—";details.setText(k.optString("name","Private server")+"\nExpires  "+until+"\nUsed  "+vipBytes(used)+(k.isNull("quota")?" · Unlimited":" / "+vipBytes(k.optLong("quota"))+"\nRemaining  "+vipBytes(Math.max(0,k.optLong("quota")-used)))+"\nDevice locked · 1 device"+(vpn.vipMode()?"\nSelected network":""));}}};
        vipPageRender.run();dialog.setOnDismissListener(d->{vipPageRender=null;lightwayPageRender=null;vipPageShowing=false;checkVipFile();});showFullPicker(dialog,panel);loadVipDetails(true);
    }
    private android.graphics.drawable.Drawable networkCountrySurface(boolean selected){
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x227fc5ff),new android.graphics.drawable.ColorDrawable(selected?(dark?0x334f8fc9:0x335a91cc):android.graphics.Color.TRANSPARENT),null);
    }
    private android.graphics.drawable.Drawable vipCardSurface(boolean clickable){
        int radius=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?12:22;
        android.graphics.drawable.Drawable surface=PageSurface.card(dark,getResources().getDisplayMetrics().density,radius);
        return clickable?new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(dark?0x227fc5ff:0x222b75c5),surface,shape(0xffffffff,radius,0)):surface;
    }
    private LinearLayout vipSection(LinearLayout parent,String title,String hint,int drawable){
        LinearLayout card=column();card.setBackground(vipCardSurface(false));card.setClipToOutline(true);LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2);size.bottomMargin=dp(8);parent.addView(card,size);
        int tint=dark?0xFFF5C467:0xFFA36308;
        if(title.equals("Lightway")){drawable=R.drawable.ic_vip_lightway;tint=dark?0xFFFFC66D:0xFFC46C09;}
        else if(title.startsWith("Outline")){tint=dark?0xFF7DB8FF:0xFF2563EB;}
        else if(title.startsWith("Psiphon")){drawable=R.drawable.ic_vip_psiphon;tint=dark?0xFFFFA0A8:0xFFCC4F64;}
        else if(title.startsWith("Trojan")){drawable=R.drawable.ic_vip_trojan;tint=dark?0xFFC4A7FF:0xFF7952B3;}
        else if(title.startsWith("OpenVPN")){tint=GREEN;}
        LinearLayout header=row();header.setPadding(dp(12),0,dp(12),0);header.setBackground(networkCountrySurface(false));header.setFocusable(true);header.setTag("vip_section_"+title);
        ImageView icon=new ImageView(this);icon.setImageResource(drawable);icon.setImageTintList(android.content.res.ColorStateList.valueOf(tint));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams iconSize=new LinearLayout.LayoutParams(dp(22),dp(22));iconSize.setMarginEnd(dp(10));header.addView(icon,iconSize);header.addView(text(title,13,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));ImageView arrow=networkChevron(true);header.addView(arrow,new LinearLayout.LayoutParams(dp(28),-1));card.addView(header,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout content=column();content.setPadding(dp(14),0,dp(14),dp(12));content.setVisibility(View.GONE);TextView subtitle=text(hint,11,MUTED,false);subtitle.setPadding(0,dp(3),0,dp(10));content.addView(subtitle);card.addView(content,new LinearLayout.LayoutParams(-1,-2));header.setContentDescription("Show "+title);if(Build.VERSION.SDK_INT>=30)header.setStateDescription("Collapsed");
        header.setOnClickListener(v->{android.transition.TransitionManager.endTransitions(parent);boolean show=content.getVisibility()!=View.VISIBLE;boolean animate=android.animation.ValueAnimator.areAnimatorsEnabled();if(animate){android.transition.AutoTransition transition=new android.transition.AutoTransition();transition.setDuration(200);transition.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());android.transition.TransitionManager.beginDelayedTransition(parent,transition);}content.setVisibility(show?View.VISIBLE:View.GONE);arrow.animate().cancel();if(animate)arrow.animate().rotation(show?180f:0f).setDuration(200).start();else arrow.setRotation(show?180f:0f);header.setContentDescription((show?"Hide ":"Show ")+title);if(Build.VERSION.SDK_INT>=30)header.setStateDescription(show?"Expanded":"Collapsed");});
        return content;
    }
    private android.graphics.drawable.Drawable vipActionBackground(){
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},shape(dark?0xff28394d:0xffe2e9f1,14,0));
        states.addState(new int[]{},shape(dark?0xff28577f:0xffd6e7fc,14,dark?0xff4679a3:0xffa7c5e8));
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(dark?0x337fc5ff:0x332b75c5),states,shape(0xffffffff,14,0));
    }
    private void vipActionPair(LinearLayout parent,Button primary,String first,Button secondary,String second){
        LinearLayout actions=row();Button[] buttons={primary,secondary};String[] labels={first,second};for(int i=0;i<2;i++){Button button=buttons[i];button.setContentDescription(button.getText());button.setText(labels[i]);button.setAllCaps(false);button.setBackgroundTintList(null);button.setBackground(vipActionBackground());button.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{dark?0xff8c9caf:0xff708297,dark?0xffedf6ff:0xff194f87}));button.setStateListAnimator(null);button.setElevation(dp(2));glassTouch(button);button.setTextSize(13);button.setMinHeight(0);button.setMinimumHeight(0);button.setPadding(dp(8),0,dp(8),0);LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(42),1);if(i==0)size.setMarginEnd(dp(8));actions.addView(button,size);}parent.addView(actions);
    }
    private String vipBytes(long n){return String.format(Locale.getDefault(),"%.1f %s",n>=1000000000L?n/1e9:n>=1000000?n/1e6:n/1e3,n>=1000000000L?"GB":n>=1000000?"MB":"KB");}
    private RecentNetwork currentRecentNetwork(){
        var p=getSharedPreferences("settings",0);RecentNetwork.Kind kind;String country="AUTO",server="";
        if(vpn.psiphonMode())kind=vpn.managedPsiphonMode()?RecentNetwork.Kind.PSIPHON_MANAGED:RecentNetwork.Kind.PSIPHON_PROFILE;
        else if(vpn.privateOpenVpnMode())kind=vpn.managedUdpMode()?RecentNetwork.Kind.UDP_MANAGED:RecentNetwork.Kind.UDP_PROFILE;
        else if(vpn.lightwayMode())kind=RecentNetwork.Kind.LIGHTWAY;else if(vpn.vipMode())kind=RecentNetwork.Kind.VIP;
        else if(vpn.privateTrojanMode())kind=RecentNetwork.Kind.TROJAN_PRIVATE;else if(vpn.privateOutlineMode())kind=RecentNetwork.Kind.OUTLINE_PRIVATE;
        else if(vpn.autoMode())kind=RecentNetwork.Kind.AUTO;else if(vpn.dnsMode())kind=RecentNetwork.Kind.DNS;else if(vpn.torMode())kind=RecentNetwork.Kind.TOR;
        else if(vpn.vlessMode()){kind=vpn.publicVlessMode()?RecentNetwork.Kind.VLESS:RecentNetwork.Kind.VLESS_IMPORTED;country=vpn.vlessCountry();}
        else if(vpn.outlineMode()){kind=RecentNetwork.Kind.SHADOWSOCKS;server=p.getString("outline_server","AUTO");country=p.getString("outline_country","AUTO");}
        else if(vpn.freeMode()){kind=RecentNetwork.Kind.OPENVPN;server=vpn.gateTransport().name();country=vpn.freeAuto()?"AUTO":vpn.freeCountry();}else kind=RecentNetwork.Kind.WARP;
        return new RecentNetwork(kind,country,server,!vpn.store.usingDefault());
    }
    private void rememberRecentNetwork(boolean force){
        try{RecentNetwork entry=currentRecentNetwork();var p=getSharedPreferences("recent-networks",0);if(!force&&entry.id().equals(p.getString("observed","")))return;String stored=p.getString("entries","[]"),updated=RecentNetwork.add(stored,entry);if(!stored.equals(updated)||!entry.id().equals(p.getString("observed","")))p.edit().putString("entries",updated).putString("observed",entry.id()).apply();}catch(IllegalArgumentException ignored){}
    }
    private String recentLabel(RecentNetwork entry){
        String region=entry.country.equals("AUTO")?"Auto":ExitCountry.label(entry.country);
        switch(entry.kind){case WARP:return "WARP · "+(entry.importedWarp?"Imported profile":"Built-in profile");case AUTO:return "Auto · WARP → REALITY";case DNS:return "1.1.1.1 · DNS only";case TOR:return "Tor · Automatic circuit";case OPENVPN:return region+" · OpenVPN "+GateTransport.read(entry.server).label();case VLESS:return region+" · REALITY";case VLESS_IMPORTED:return "REALITY · Imported key";case SHADOWSOCKS:return region+" · Shadowsocks";case VIP:return "VIP · Private server";case LIGHTWAY:return "VIP · Lightway";case PSIPHON_MANAGED:return "VIP · Psiphon key";case PSIPHON_PROFILE:return "VIP · Psiphon profile";case UDP_MANAGED:return "VIP · OpenVPN UDP key";case UDP_PROFILE:return "VIP · OpenVPN UDP profile";case OUTLINE_PRIVATE:return "VIP · Outline";case TROJAN_PRIVATE:return "VIP · Trojan";default:return "VPN";}
    }
    private int recentIcon(RecentNetwork entry){switch(entry.kind){case WARP:case AUTO:return R.drawable.ic_network_cloud;case DNS:return R.drawable.ic_network_dns;case TOR:return R.drawable.ic_network_tor;case SHADOWSOCKS:case OUTLINE_PRIVATE:return R.drawable.ic_network_plane;case VIP:return R.drawable.ic_network_vip;case LIGHTWAY:return R.drawable.ic_vip_lightway;case PSIPHON_MANAGED:case PSIPHON_PROFILE:return R.drawable.ic_vip_psiphon;case TROJAN_PRIVATE:return R.drawable.ic_vip_trojan;default:return R.drawable.ic_network_lock;}}
    private void validateRecentNetwork(RecentNetwork entry)throws Exception{
        switch(entry.kind){
            case WARP:case AUTO:if(entry.importedWarp&&!vpn.store.hasImported())throw new IOException();break;
            case VLESS_IMPORTED:VlessProfile.parse(new ProfileStore(this,"vless_import").load());break;
            case OUTLINE_PRIVATE:OutlineServer.parsePrivate(new ProfileStore(this,"outline_private").load());break;
            case TROJAN_PRIVATE:TrojanProfile.parse(new ProfileStore(this,"trojan_private").load());break;
            case PSIPHON_PROFILE:PsiphonProfile.parse(new ProfileStore(this,"psiphon_private").load());break;
            case UDP_PROFILE:PrivateOpenVpnProfile.parse(new ProfileStore(this,"openvpn_private").load());break;
            case VIP:case LIGHTWAY:case PSIPHON_MANAGED:case UDP_MANAGED:String slot=entry.kind==RecentNetwork.Kind.LIGHTWAY?"device-lightway":entry.kind==RecentNetwork.Kind.PSIPHON_MANAGED?"device-psiphon":entry.kind==RecentNetwork.Kind.UDP_MANAGED?"device-openvpn":"device-vip";if(!"Active".equals(vipState(new com.kvpn.vip.DeviceVip(this,slot).load())))throw new IOException();break;
            default:break;
        }
    }
    private void applyRecentNetwork(RecentNetwork entry){
        if(entry.kind==RecentNetwork.Kind.WARP||entry.kind==RecentNetwork.Kind.AUTO){if(entry.importedWarp){try{vpn.store.useImported();}catch(IOException unavailable){notice("Profile unavailable","Import a current profile before selecting this recent network.");return;}}else vpn.store.useDefault();}
        var editor=getSharedPreferences("settings",0).edit();for(var item:entry.settings().entrySet()){if(item.getValue() instanceof Boolean)editor.putBoolean(item.getKey(),(Boolean)item.getValue());else editor.putString(item.getKey(),(String)item.getValue());}editor.apply();render();
    }
    private void showRecentNetworks(Dialog page){
        java.util.List<RecentNetwork> entries=RecentNetwork.read(getSharedPreferences("recent-networks",0).getString("entries","[]"));if(entries.isEmpty()){notice("Recent networks","No recent selections yet. Choose a network first.");return;}
        ListView list=new ListView(this);list.setDivider(null);list.setBackgroundColor(Color.TRANSPARENT);list.setAdapter(new BaseAdapter(){public int getCount(){return entries.size();}public Object getItem(int p){return entries.get(p);}public long getItemId(int p){return p;}public View getView(int p,View recycled,android.view.ViewGroup parent){RecentNetwork entry=entries.get(p);LinearLayout row=row();row.setPadding(dp(12),dp(12),dp(12),dp(12));row.setMinimumHeight(dp(48));ImageView icon=new ImageView(MainActivity.this);icon.setImageResource(recentIcon(entry));int tint=entry.kind==RecentNetwork.Kind.WARP||entry.kind==RecentNetwork.Kind.LIGHTWAY?(dark?0xffffbc66:0xffc46c09):entry.kind==RecentNetwork.Kind.DNS||entry.kind==RecentNetwork.Kind.SHADOWSOCKS||entry.kind==RecentNetwork.Kind.OUTLINE_PRIVATE?(dark?0xff7db8ff:0xff2563eb):entry.kind==RecentNetwork.Kind.TOR||entry.kind==RecentNetwork.Kind.TROJAN_PRIVATE?(dark?0xffc4a7ff:0xff7952b3):GREEN;icon.setImageTintList(android.content.res.ColorStateList.valueOf(tint));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams iconSize=new LinearLayout.LayoutParams(dp(22),dp(22));iconSize.setMarginEnd(dp(12));row.addView(icon,iconSize);TextView label=text(recentLabel(entry),13,TEXT,false);label.setMaxLines(2);row.addView(label,new LinearLayout.LayoutParams(0,-2,1));row.setContentDescription(recentLabel(entry));return row;}});
        FrameLayout content=new FrameLayout(this);content.addView(list,new FrameLayout.LayoutParams(-1,Math.min(dp(entries.size()*60),Math.max(dp(96),getResources().getDisplayMetrics().heightPixels-dp(240)))));
        AlertDialog popup=glassDialogs().setTitle("Recent networks").setView(content).setNegativeButton("Close",null).setNeutralButton("Clear recent",(d,w)->getSharedPreferences("recent-networks",0).edit().putString("entries","[]").apply()).create();
        list.setOnItemClickListener((parent,view,position,id)->{if(vpn.busy()||provisioning)return;RecentNetwork entry=entries.get(position);try{validateRecentNetwork(entry);}catch(Exception missing){notice("Selection unavailable","This saved profile or VIP key is missing or no longer active. Import a current key in VIP, or choose an available network.");return;}popup.dismiss();chooseNetwork(()->{applyRecentNetwork(entry);if(page!=null)page.dismiss();render();});});popup.show();
    }
    private void chooseNetwork(Runnable choice){
        if(provisioning||vpn.busy())return;
        connectionError.suppressCurrent();networkSelection.choose(vpn.status==VpnController.Status.CONNECTED,vpn::disconnect,()->{getSharedPreferences("settings",0).edit().putBoolean("psiphon_mode",false).putBoolean("auto_mode",false).putBoolean("private_openvpn",false).putBoolean("managed_openvpn",false).apply();choice.run();rememberRecentNetwork(true);});
        render();
    }
    private void networkMenu(){
        outlinePickerShowing=false;vipPageShowing=false;settingsPageShowing=false;
        if(provisioning||vpn.busy()){notice("Please wait","Finish setup or disconnecting before choosing a network.");return;}
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout panel=column();panel.setBackground(new NetworkBackdrop(this,dark,BG));panel.setPadding(dp(12),dp(4),dp(12),dp(4));
        Dialog dialog=newInlinePage();dialog.setContentView(panel);networkPicker=dialog;
        LinearLayout heading=row();TextView label=text("Choose network",16,TEXT,true);heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton recent=iconButton(R.drawable.ic_recent,"Recent VPN selections");recent.setTooltipText("Recent networks");heading.addView(recent,new LinearLayout.LayoutParams(dp(44),dp(44)));recent.setOnClickListener(v->showRecentNetworks(dialog));
        TextView close=text("×",25,MUTED,false);center(close);close.setContentDescription("Close network chooser");close.setOnClickListener(v->navigatePage("Home",dialog));heading.addView(close,new LinearLayout.LayoutParams(dp(48),dp(44)));panel.addView(heading);
        LinearLayout countries=column();panel.addView(countries,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout automatic=row();automatic.setPadding(dp(12),0,dp(12),0);automatic.setBackground(vipCardSurface(true));ImageView autoIcon=new ImageView(this);autoIcon.setImageResource(R.drawable.ic_network_cloud);autoIcon.setImageTintList(android.content.res.ColorStateList.valueOf(GREEN));LinearLayout.LayoutParams autoIconSize=new LinearLayout.LayoutParams(dp(20),dp(20));autoIconSize.setMarginEnd(dp(10));automatic.addView(autoIcon,autoIconSize);automatic.addView(text("Auto · WARP → REALITY",13,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams autoSize=new LinearLayout.LayoutParams(-1,dp(44));autoSize.topMargin=dp(6);countries.addView(automatic,autoSize);automatic.setContentDescription("Use Auto WARP then REALITY");automatic.setOnClickListener(v->chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("auto_mode",true).putBoolean("free_vpn",false).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("outline_mode",false).putBoolean("vless_mode",false).apply();dialog.dismiss();render();}));
        LinearLayout warp=row();warp.setPadding(dp(12),0,dp(12),0);warp.setBackground(vipCardSurface(true));
        android.widget.ImageView warpIcon=new android.widget.ImageView(this);warpIcon.setImageResource(R.drawable.ic_network_cloud);warpIcon.setImageTintList(android.content.res.ColorStateList.valueOf(dark?0xFFFFBC66:0xFFD96B16));warpIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams warpIconSize=new LinearLayout.LayoutParams(dp(20),dp(20));warpIconSize.setMarginEnd(dp(10));warp.addView(warpIcon,warpIconSize);
        warp.addView(text("WARP · Automatic location",13,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams warpSize=new LinearLayout.LayoutParams(-1,dp(44));warpSize.topMargin=dp(6);countries.addView(warp,warpSize);
        LinearLayout dnsChoice=row();dnsChoice.setPadding(dp(12),0,dp(12),0);dnsChoice.setBackground(vipCardSurface(true));
        android.widget.ImageView dnsIcon=new android.widget.ImageView(this);dnsIcon.setImageResource(R.drawable.ic_network_dns);dnsIcon.setImageTintList(android.content.res.ColorStateList.valueOf(dark?0xFF7DB8FF:0xFF2563EB));dnsIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams dnsIconSize=new LinearLayout.LayoutParams(dp(20),dp(20));dnsIconSize.setMarginEnd(dp(10));dnsChoice.addView(dnsIcon,dnsIconSize);
        dnsChoice.addView(text("1.1.1.1 · DNS only",13,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams dnsSize=new LinearLayout.LayoutParams(-1,dp(44));dnsSize.topMargin=dp(6);countries.addView(dnsChoice,dnsSize);dnsChoice.setContentDescription("Use 1.1.1.1 DNS only");
        dnsChoice.setOnClickListener(v->{if(vpn.busy())return;chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("free_vpn",true).putBoolean("dns_only",true).putBoolean("tor_mode",false).putBoolean("vless_mode",false).putBoolean("outline_mode",false).apply();dialog.dismiss();render();});});
        warp.setContentDescription("Use WARP automatic location");warp.setOnClickListener(v->{if(vpn.busy())return;chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",false).putBoolean("vless_mode",false).apply();dialog.dismiss();render();});});
        addTorChoice(countries,dialog);
        java.util.concurrent.Future<?>[] vlessTask={null};boolean[] vlessLoaded={false};LinearLayout vlessBody=column();addNetworkSection(countries,"VLESS + REALITY",vlessBody,()->{if(!vlessLoaded[0]){vlessLoaded[0]=true;populatePublicVless(dialog,vlessBody,false,vlessTask);}},true);
        java.util.concurrent.Future<?>[] inlineTask={null};boolean[] outlineLoaded={false};
        LinearLayout outlineBody=column();addNetworkSection(countries,"Shadowsocks",outlineBody,()->{if(!outlineLoaded[0]){outlineLoaded[0]=true;populateOutline(dialog,outlineBody,false,inlineTask);}},true);
        java.lang.Runnable[] loadCountries={null};boolean[] requested={false};
        LinearLayout openVpnBody=column();addNetworkSection(countries,"OpenVPN",openVpnBody,()->{if(!requested[0]&&loadCountries[0]!=null){requested[0]=true;loadCountries[0].run();}},true);
        GateTransport[] protocol={vpn.gateTransport()};
        LinearLayout chooser=row();chooser.setPadding(dp(5),0,dp(5),0);
        openVpnBody.addView(chooser,new LinearLayout.LayoutParams(-1,dp(42)));
        LinearLayout tabs=row();tabs.setBackground(glass(15,false));tabs.setPadding(dp(3),dp(3),dp(3),dp(3));
        chooser.addView(tabs,new LinearLayout.LayoutParams(0,dp(38),1));
        ImageButton reload=iconButton(R.drawable.ic_material_refresh,"Refresh OpenVPN countries");
        reload.setPadding(dp(10),dp(10),dp(10),dp(10));chooser.addView(reload,new LinearLayout.LayoutParams(dp(42),dp(42)));
        TextView source=text("Loading…",10,MUTED,false);source.setGravity(Gravity.CENTER);
        openVpnBody.addView(source,new LinearLayout.LayoutParams(-1,dp(21)));
        FrameLayout listArea=new FrameLayout(this);listArea.setBackgroundColor(android.graphics.Color.TRANSPARENT);openVpnBody.addView(listArea,new LinearLayout.LayoutParams(-1,0,1));
        GridView list=new GridView(this);list.setNumColumns(wide?Math.max(2,(getResources().getConfiguration().screenWidthDp-24)/260):1);list.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);list.setHorizontalSpacing(dp(8));list.setVerticalSpacing(dp(2));list.setPadding(dp(3),dp(3),dp(3),dp(3));listArea.addView(list,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout loading=column();loading.setGravity(Gravity.CENTER);loading.setPadding(dp(24),0,dp(24),0);
        ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleLarge);progress.setIndeterminate(true);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(dark?0xFF7DB8FF:0xFF2563EB));progress.setContentDescription("Loading available countries");loading.addView(progress,new LinearLayout.LayoutParams(dp(40),dp(40)));
        TextView loadingLabel=text("Loading countries",12,MUTED,false);center(loadingLabel);LinearLayout.LayoutParams caption=new LinearLayout.LayoutParams(-2,-2);caption.topMargin=dp(12);loading.addView(loadingLabel,caption);listArea.addView(loading,new FrameLayout.LayoutParams(-1,-1));
        java.util.List<String> codes=new java.util.ArrayList<>();java.util.Map<String,Integer> counts=new java.util.HashMap<>();String[] selected={currentRecentNetwork().kind==RecentNetwork.Kind.OPENVPN?(vpn.freeAuto()?"AUTO":vpn.freeCountry()):""};
        GateQuality.Result[] quality={new GateQuality.Result(java.util.Collections.emptyMap(),java.util.Collections.emptySet())};java.util.List<GateDirectory.Server> measuredServers=new java.util.ArrayList<>(),allServers=new java.util.ArrayList<>();
        java.util.Set<String> udpCountries=new java.util.HashSet<>();boolean[] measured={false};
        BaseAdapter adapter=new BaseAdapter(){public int getCount(){return codes.size();}public Object getItem(int position){return codes.get(position);}public long getItemId(int position){return position;}
            public View getView(int position,View recycled,android.view.ViewGroup parent){String code=codes.get(position);LinearLayout item=row();item.setPadding(dp(10),0,dp(10),0);item.setMinimumHeight(dp(44));item.setBackground(networkCountrySurface(protocol[0]==vpn.gateTransport()&&code.equals(selected[0])));TextView country=text(code.equals("AUTO")?"⚡ Auto":ExitCountry.label(code),12,TEXT,true);country.setSingleLine(true);country.setEllipsize(android.text.TextUtils.TruncateAt.END);item.addView(country,new LinearLayout.LayoutParams(0,-2,1));int count=counts.getOrDefault(code,0);
                LinearLayout detail=column();detail.setGravity(Gravity.END);detail.setPadding(dp(8),0,0,0);
                if(code.equals("AUTO")){
                    detail.addView(text(protocol[0]==GateTransport.AUTO?"UDP first · TCP fallback":protocol[0].name()+" only",10,MUTED,false));
                }else if(protocol[0]==GateTransport.UDP||protocol[0]==GateTransport.AUTO&&udpCountries.contains(code)){
                    detail.addView(text(protocol[0]==GateTransport.AUTO?"UDP available":"UDP · "+count+(count==1?" server":" servers"),11,MUTED,false));
                }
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

                }
                item.addView(detail);return item;}};
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent,view,position,id)->{
            if(position<0||position>=codes.size()||vpn.busy())return;
            String code=codes.get(position);
            RecentNetwork entry=new RecentNetwork(RecentNetwork.Kind.OPENVPN,code,protocol[0].name(),false);
            chooseNetwork(()->{applyRecentNetwork(entry);dialog.dismiss();render();});
        });
        showFullPicker(dialog,panel);
        java.util.concurrent.Future<?>[] directoryTask={null},sampleTask={null};
        int[] revision={0};
        dialog.setOnDismissListener(d->{
            revision[0]++;
            for(java.util.concurrent.Future<?> task:new java.util.concurrent.Future<?>[]{directoryTask[0],sampleTask[0],inlineTask[0],vlessTask[0]})
                if(task!=null)task.cancel(true);
        });
        String[] directoryLabel={""};
        java.util.Map<String,Long> udpScores=new java.util.HashMap<>();
        Runnable rankCountries=()->codes.sort((x,y)->{
            if(x.equals(y))return 0;
            if(x.equals("AUTO"))return -1;
            if(y.equals("AUTO"))return 1;
            if(protocol[0]!=GateTransport.TCP){
                int score=Long.compare(udpScores.getOrDefault(y,Long.MIN_VALUE),udpScores.getOrDefault(x,Long.MIN_VALUE));
                if(score!=0)return score;
            }
            if(measured[0]&&protocol[0]!=GateTransport.UDP){
                int order=Long.compare(quality[0].best(x,measuredServers),quality[0].best(y,measuredServers));
                if(order!=0)return order;
            }
            return new Locale("",x).getDisplayCountry(Locale.ENGLISH).compareTo(new Locale("",y).getDisplayCountry(Locale.ENGLISH));
        });
        Runnable filter=()->{
            for(int i=0;i<tabs.getChildCount();i++){
                TextView tab=(TextView)tabs.getChildAt(i);boolean active=protocol[0].ordinal()==i;
                tab.setSelected(active);tab.setTextColor(active?(dark?0xff112438:Color.WHITE):MUTED);
                tab.setBackground(active?shape(dark?0xff9ec7ff:0xff2563eb,12,0):null);
            }
            if(allServers.isEmpty())return;
            counts.clear();codes.clear();
            for(GateDirectory.Server server:protocol[0].filter(allServers))
                counts.put(server.country,counts.getOrDefault(server.country,0)+1);
            codes.addAll(counts.keySet());
            rankCountries.run();
            if(!codes.isEmpty())codes.add(0,"AUTO");
            source.setText(codes.isEmpty()?"No "+protocol[0].label()+" servers · Refresh or change protocol":
                    directoryLabel[0]+" · "+(protocol[0]==GateTransport.AUTO?"UDP first":protocol[0]==GateTransport.UDP?"VPN Gate score":"TCP response"));
            adapter.notifyDataSetChanged();list.setSelection(0);
            if(protocol[0]!=GateTransport.UDP&&sampleTask[0]==null&&!measuredServers.isEmpty()){
                int id=revision[0];
                var snapshot=new java.util.ArrayList<>(measuredServers);
                sampleTask[0]=io.submit(()->{
                    try{
                        var tested=GateQuality.scan(snapshot,null,null,()->Thread.currentThread().isInterrupted());
                        runOnUiThread(()->{
                            if(id!=revision[0]||!dialog.isShowing()||isDestroyed())return;
                            quality[0]=tested;measured[0]=true;rankCountries.run();adapter.notifyDataSetChanged();
                        });
                    }catch(InterruptedException canceled){Thread.currentThread().interrupt();}
                });
            }
        };
        for(GateTransport option:GateTransport.values()){
            TextView tab=text(option.label(),12,TEXT,true);tab.setGravity(Gravity.CENTER);tab.setFocusable(true);
            tab.setContentDescription("OpenVPN "+option.label());
            tab.setOnClickListener(v->{protocol[0]=option;filter.run();});
            tabs.addView(tab,new LinearLayout.LayoutParams(0,-1,1));
        }
        filter.run();
        reload.setOnClickListener(v->loadCountries[0].run());
        loadCountries[0]=()->{
            int id=++revision[0];
            if(sampleTask[0]!=null)sampleTask[0].cancel(true);
            sampleTask[0]=null;measured[0]=false;
            allServers.clear();measuredServers.clear();udpCountries.clear();codes.clear();adapter.notifyDataSetChanged();
            reload.setEnabled(false);loading.setVisibility(View.VISIBLE);loadingLabel.setText("Loading countries");source.setText("");
            directoryTask[0]=io.submit(()->{
                try{
                    GateRepository.Result result=GateRepository.load(this,id>1);
                    var tcp=GateTransport.TCP.filter(result.servers);
                    var udp=GateTransport.UDP.filter(result.servers);
                    runOnUiThread(()->{
                        if(id!=revision[0]||isFinishing()||isDestroyed()||!dialog.isShowing())return;
                        allServers.addAll(result.servers);measuredServers.addAll(tcp);
                        directoryLabel[0]=result.source;udpScores.clear();
                        for(var server:udp){
                            udpCountries.add(server.country);
                            udpScores.merge(server.country,server.score,Math::max);
                        }
                        loading.setVisibility(View.GONE);reload.setEnabled(true);filter.run();
                    });
                }catch(Exception unavailable){
                    runOnUiThread(()->{
                        if(id!=revision[0]||isDestroyed()||!dialog.isShowing())return;
                        loading.setVisibility(View.GONE);reload.setEnabled(true);source.setText("Countries unavailable · Tap refresh to retry");
                    });
                }
            });
        };

    }
    private ImageView networkChevron(boolean expandable){
        ImageView arrow=new ImageView(this);arrow.setImageResource(expandable?R.drawable.ic_expand_more:R.drawable.ic_chevron_right);arrow.setImageTintList(android.content.res.ColorStateList.valueOf(MUTED));arrow.setScaleType(ImageView.ScaleType.CENTER);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return arrow;
    }
    private void addTorChoice(LinearLayout parent,Dialog dialog){
        LinearLayout tor=row();tor.setPadding(dp(12),0,dp(12),0);tor.setBackground(vipCardSurface(true));
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.ic_network_tor);icon.setImageTintList(android.content.res.ColorStateList.valueOf(dark?0xFFC4A7FF:0xFF7952B3));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(20),dp(20));size.setMarginEnd(dp(10));tor.addView(icon,size);
        tor.addView(text("Tor · Automatic circuit",13,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams rowSize=new LinearLayout.LayoutParams(-1,dp(44));rowSize.topMargin=dp(6);parent.addView(tor,rowSize);
        tor.setContentDescription("Use Tor automatic circuit, experimental");tor.setOnClickListener(v->{if(vpn.busy())return;chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("free_vpn",true).putBoolean("dns_only",false).putBoolean("tor_mode",true).putBoolean("vless_mode",false).putBoolean("outline_mode",false).apply();dialog.dismiss();render();});});
    }
    private void torConsent(){glassDialogs().setTitle("Tor · experimental")
        .setMessage("Tor is a free volunteer network. The first connection can take a few minutes and some networks block it. If you previously accepted and set up WARP, your personal WARP profile may carry the Tor connection on blocked networks; its final exit remains Tor. K VPN routes TCP and DNS through Tor; other UDP is blocked, so calls, games and some apps may not work. Exit relays can observe unencrypted traffic; use HTTPS. This does not provide Tor Browser's browser fingerprint protections. Tor chooses the circuit automatically; country and speed are not guaranteed. K VPN checks check.torproject.org and example.com through the VPN before showing Connected. Country lookup uses ipwho.is through it. Other VPN profiles are kept.")
        .setNeutralButton("About Tor",(d,w)->open("https://www.torproject.org/"))
        .setNegativeButton("Cancel",null).setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("tor_terms_accepted",true).apply();requestConnection();}).show();}
    private void addNetworkSection(LinearLayout parent,String title,LinearLayout body,Runnable onShow,boolean fill){
        LinearLayout section=column();section.setBackground(vipCardSurface(false));section.setClipToOutline(true);LinearLayout.LayoutParams sectionSize=new LinearLayout.LayoutParams(-1,-2);sectionSize.topMargin=dp(6);parent.addView(section,sectionSize);LinearLayout toggle=row();toggle.setPadding(dp(12),0,dp(12),0);toggle.setBackground(networkCountrySurface(false));
        android.widget.ImageView icon=new android.widget.ImageView(this);icon.setImageResource(title.startsWith("VIP")?R.drawable.ic_network_vip:title.equals("WARP")?R.drawable.ic_network_cloud:title.equals("Shadowsocks")?R.drawable.ic_network_plane:R.drawable.ic_network_lock);icon.setImageTintList(android.content.res.ColorStateList.valueOf(title.startsWith("VIP")?(dark?0xFFF5C467:0xFFA36308):title.equals("WARP")?(dark?0xFFFFBC66:0xFFD96B16):title.equals("Shadowsocks")?(dark?0xFF7DB8FF:0xFF2563EB):GREEN));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams iconSize=new LinearLayout.LayoutParams(dp(20),dp(20));iconSize.setMarginEnd(dp(10));toggle.addView(icon,iconSize);
        toggle.addView(text(title,13,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));ImageView arrow=networkChevron(true);toggle.addView(arrow,new LinearLayout.LayoutParams(dp(28),-1));
        toggle.setContentDescription("Show "+title);LinearLayout.LayoutParams headerSize=new LinearLayout.LayoutParams(-1,dp(44));section.addView(toggle,headerSize);
        body.setVisibility(View.GONE);LinearLayout.LayoutParams bodySize=new LinearLayout.LayoutParams(-1,fill?0:-2,fill?1:0);body.setPadding(dp(4),0,dp(4),dp(4));section.addView(body,bodySize);
        toggle.setOnClickListener(v->{android.transition.TransitionManager.endTransitions(parent);boolean show=body.getVisibility()!=View.VISIBLE;boolean animate=android.animation.ValueAnimator.areAnimatorsEnabled();if(animate){android.transition.AutoTransition transition=new android.transition.AutoTransition();transition.setDuration(200);transition.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());android.transition.TransitionManager.beginDelayedTransition(parent,transition);}body.setVisibility(show?View.VISIBLE:View.GONE);LinearLayout.LayoutParams expanded=(LinearLayout.LayoutParams)section.getLayoutParams();expanded.height=show&&fill?0:-2;expanded.weight=show&&fill?1:0;section.setLayoutParams(expanded);arrow.animate().cancel();if(animate)arrow.animate().rotation(show?180f:0f).setDuration(200).start();else arrow.setRotation(show?180f:0f);toggle.setContentDescription((show?"Hide ":"Show ")+title);if(show&&onShow!=null)onShow.run();});
    }

    private void showFullPicker(Dialog dialog,LinearLayout panel){
        LinearLayout nav=navigationBar(vipPageShowing?"VIP":"Networks",dialog);LinearLayout.LayoutParams navSize=new LinearLayout.LayoutParams(-1,-2);navSize.topMargin=dp(6);panel.addView(nav,navSize);
        applyPageInsets(panel);
        if(!(dialog instanceof InlinePage)&&dialog.getWindow()!=null)dialog.getWindow().setWindowAnimations(0);dialog.show();if(dialog.getWindow()!=null){Window window=dialog.getWindow();window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));window.getDecorView().setPadding(0,0,0,0);window.setStatusBarColor(BG);window.setNavigationBarColor(BG);
            int bars=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;if(!dark)bars|=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;window.getDecorView().setSystemUiVisibility(bars);
            window.setLayout(-1,-1);if(Build.VERSION.SDK_INT>=29)window.getDecorView().setForceDarkAllowed(false);panel.requestApplyInsets();}
    }
    private void publicVlessConsent(){glassDialogs().setTitle("Free REALITY · public servers")
        .setMessage("Keys come from the Au1rxx public directory. Its maintainer does not operate or verify the privacy of these independent servers. Operators can see connection metadata and unencrypted traffic; logging policies are unknown. Keys and countries can stop working. Country labels come from the directory and actual exit location may differ. K VPN fetches keys over HTTPS and caches them encrypted for up to 24 hours, separately from your imported key. Connected requires verified HTTPS through the VPN; country lookup uses ipwho.is through it.")
        .setNeutralButton("Source",(d,w)->open(VlessDirectory.SOURCE)).setNegativeButton("Cancel",null).setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("vless_public_terms",true).apply();requestConnection();}).show();}
    private TcpQuality qualitySession(View list){
        TcpQuality quality=new TcpQuality();list.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){}public void onViewDetachedFromWindow(View v){quality.close();}});return quality;
    }
    private View qualityRow(String label,Long ms){
        LinearLayout item=row();item.setPadding(dp(10),0,dp(10),0);item.setMinimumHeight(dp(48));item.setBackground(networkCountrySurface(false));TextView name=text(label,12,TEXT,true);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);item.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        if(ms==null)return item;
        int strength=TcpQuality.strength(ms);int color=ms>=0?(ms<=150?GREEN:ms<=300?(dark?0xFFFFBC66:0xFFA65D00):(dark?0xFFFFA0A8:0xFFB54752)):ms==TcpQuality.FAILED?(dark?0xFFFFA0A8:0xFFB54752):MUTED;
        LinearLayout detail=row();detail.setPadding(dp(8),0,0,0);LinearLayout bars=row();bars.setGravity(Gravity.BOTTOM);bars.setContentDescription(ms>=0?(strength==4?"Good":strength==2?"Fair":"Slow")+" TCP response":"No TCP sample");for(int i=0;i<4;i++){View bar=new View(this);bar.setBackground(shape(i<strength?color:MUTED,1,0));bar.setAlpha(i<strength?1f:.25f);LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(3),dp(4+i*3));size.setMarginEnd(dp(2));bars.addView(bar,size);}LinearLayout.LayoutParams iconSize=new LinearLayout.LayoutParams(dp(20),dp(14));iconSize.setMarginEnd(dp(5));detail.addView(bars,iconSize);detail.addView(text(TcpQuality.label(ms),10,color,true));item.addView(detail);item.setContentDescription(label+", "+TcpQuality.label(ms)+". TCP response on the current connection, not VPN download speed or mobile signal strength.");return item;
    }
    private void populatePublicVless(Dialog dialog,LinearLayout body,boolean refresh,java.util.concurrent.Future<?>[] task){
        LinearLayout tools=row();TextView source=text("Loading…",10,MUTED,false);tools.addView(source,new LinearLayout.LayoutParams(0,-2,1));TextView add=text("＋",24,MUTED,false);center(add);add.setContentDescription("Import VLESS key");tools.addView(add,new LinearLayout.LayoutParams(dp(44),dp(36)));add.setOnClickListener(v->importVlessKey(dialog));body.addView(tools);source.setOnClickListener(v->{if(task[0]!=null)task[0].cancel(true);body.removeAllViews();populatePublicVless(dialog,body,true,task);});
        if(new ProfileStore(this,"vless_import").exists()){TextView imported=text("Use imported key  ›",12,TEXT,true);imported.setGravity(Gravity.CENTER_VERTICAL);imported.setPadding(dp(12),0,dp(12),0);body.addView(imported,new LinearLayout.LayoutParams(-1,dp(40)));imported.setOnClickListener(v->{chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",true).putBoolean("vless_mode",true).putBoolean("outline_mode",false).putBoolean("vless_public_mode",false).putBoolean("vip_mode",false).putBoolean("vless_terms_accepted",false).apply();dialog.dismiss();render();});});}
        FrameLayout area=new FrameLayout(this);area.setBackgroundColor(android.graphics.Color.TRANSPARENT);body.addView(area,new LinearLayout.LayoutParams(-1,0,1));ListView list=new ListView(this);list.setDivider(null);TcpQuality quality=qualitySession(list);area.addView(list,new FrameLayout.LayoutParams(-1,-1));ProgressBar spinner=new ProgressBar(this);spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(dark?0xFF7DB8FF:0xFF2563EB));area.addView(spinner,new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.CENTER));
        java.util.List<String> codes=new java.util.ArrayList<>();list.setOnItemClickListener((parent,view,position,id)->{if(vpn.busy()||position<0||position>=codes.size())return;chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",true).putBoolean("vless_mode",true).putBoolean("outline_mode",false).putBoolean("vless_public_mode",true).putString("vless_country",codes.get(position)).apply();dialog.dismiss();render();});});
        task[0]=io.submit(()->{try{VlessDirectory.Countries result=VlessDirectory.countries(this,refresh);runOnUiThread(()->{if(isFinishing()||isDestroyed()||!dialog.isShowing())return;codes.add("AUTO");codes.addAll(result.codes);java.util.List<String> labels=new java.util.ArrayList<>();for(String code:codes)labels.add(code.equals("AUTO")?"⚡ Auto":ExitCountry.label(code));list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){@Override public View getView(int position,View recycled,android.view.ViewGroup parent){String code=codes.get(position);if(!code.equals("AUTO"))quality.request(code,()->{VlessDirectory.Keys keys=VlessDirectory.keys(MainActivity.this,code,false);long best=Long.MAX_VALUE;int sampled=0;for(VlessProfile profile:keys.profiles){if(quality.closed()||Thread.currentThread().isInterrupted())return TcpQuality.UNAVAILABLE;long ms=TcpQuality.measure(profile.host,profile.port);if(ms>=0)best=Math.min(best,ms);if(++sampled==2)break;}return best==Long.MAX_VALUE?TcpQuality.FAILED:best;},()->runOnUiThread(()->{if(!quality.closed()&&dialog.isShowing())notifyDataSetChanged();}));return qualityRow(labels.get(position),code.equals("AUTO")?null:quality.value(code));}});spinner.setVisibility(View.GONE);source.setText("Refresh countries");});}catch(Exception error){runOnUiThread(()->{if(!dialog.isShowing())return;spinner.setVisibility(View.GONE);source.setText("Countries unavailable · Tap to retry or import ＋");});}});
    }
    private void vlessConsent(){glassDialogs().setTitle(vpn.lightwayMode()?"Connect to managed Lightway":vpn.vipMode()?"Connect to VIP server":"Connect to imported server")
        .setMessage(vpn.vipMode()?"This private server is supplied by your K VPN administrator. This activation is locked to this installation. Your administrator controls expiry, total uploaded/downloaded bytes and revocation. Reinstalling requires a device reset. Server operators can see connection metadata and unencrypted traffic, so use HTTPS. The key is encrypted on this device. K VPN verifies HTTPS before Connected and uses ipwho.is through the VPN for IP country lookup.":"This server is supplied by your access-key provider. Its operator can see connection metadata and unencrypted traffic; privacy and availability depend on that provider. Importing a key does not include a free server subscription. K VPN stores the key encrypted on this device and verifies HTTPS through the VPN before showing Connected. IP country lookup uses ipwho.is through the VPN.")
        .setNegativeButton("Cancel",null).setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("vless_terms_accepted",true).apply();requestConnection();}).show();}
    private void selectVip(){getSharedPreferences("settings",0).edit().putBoolean("lightway_mode",false).putBoolean("vip_mode",true).putBoolean("vless_public_mode",false).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",true).putBoolean("outline_mode",false).putBoolean("vless_mode",true).putBoolean("vless_terms_accepted",false).apply();}
    private void importVipUri(Uri uri){
        if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a VIP key.");return;}
        provisioning=true;render();
        io.execute(()->{try(InputStream input=getContentResolver().openInputStream(uri)){
            if(input==null)throw new IOException();byte[] bytes=Streams.read(input,8193);if(bytes.length>8192)throw new IOException();
            String key=new String(bytes,StandardCharsets.UTF_8).trim();new com.kvpn.vip.DeviceVip(this).activate(key,"client",null);selectVip();
            runOnUiThread(()->{provisioning=false;if(!isFinishing()&&!isDestroyed()){render();notice("VIP key imported","VIP is locked to this installation. Your administrator manages expiry and total usage. Other VPN profiles were kept.");}});
        }catch(Exception error){runOnUiThread(()->{provisioning=false;if(!isFinishing()&&!isDestroyed()){render();notice("VIP key not imported","Choose a text file containing your kvip:// device activation key.");}});}});
    }
    private void importVlessKey(Dialog picker){importVlessKey(picker,false);}
    private void showVipImport(String scanned){lightwayScanning=false;importVlessKey(new Dialog(this),true,scanned);}
    private void scanVipQr(){
        if(provisioning||vpn.busy()||vpn.status==VpnController.Status.CONNECTED){notice("Disconnect first","Disconnect before importing a VIP key.");return;}
        Intent scan=new Intent(this,VipQrCaptureActivity.class).setAction(com.google.zxing.client.android.Intents.Scan.ACTION)
            .putExtra(com.google.zxing.client.android.Intents.Scan.FORMATS,"QR_CODE")
            .putExtra(com.google.zxing.client.android.Intents.Scan.PROMPT_MESSAGE,"Scan your private K VPN activation QR code")
            .putExtra(com.google.zxing.client.android.Intents.Scan.BEEP_ENABLED,false)
            .putExtra(com.google.zxing.client.android.Intents.Scan.BARCODE_IMAGE_ENABLED,false)
            .putExtra(com.google.zxing.client.android.Intents.Scan.ORIENTATION_LOCKED,false);
        startActivityForResult(scan,206);
    }
    private void importVlessKey(Dialog picker,boolean vip){importVlessKey(picker,vip,"");}
    private void importVlessKey(Dialog picker,boolean vip,String scanned){
        picker.dismiss();
        EditText field=new EditText(this);field.setHint(vip?"kvip://…":"vless://…");field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);field.setSingleLine(false);field.setMinLines(3);field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        LinearLayout content=column();content.setPadding(dp(20),dp(8),dp(20),dp(8));content.addView(field);
        if(vip&&!scanned.isEmpty())field.setText(scanned);
        Button qr=vip?new Button(this):null;
        if(qr!=null){qr.setText("Scan QR code");qr.setAllCaps(false);qr.setContentDescription("Scan VIP QR code");content.addView(qr,new LinearLayout.LayoutParams(-1,dp(48)));}
        AlertDialog prompt=glassDialogs().setTitle(vip?"Import VIP key":"Import VLESS + REALITY").setMessage(vip?"Paste your private device activation key. First activation locks it to this installation. Reinstalling requires a device reset by your administrator.":"Paste one TCP REALITY key. Vision is supported. Import replaces only the previous VLESS key; other VPN profiles are kept.").setView(content).setNegativeButton("Cancel",null).setPositiveButton("Import",null).create();
        if(qr!=null)qr.setOnClickListener(v->{prompt.dismiss();scanVipQr();});
        if(vip)prompt.setButton(AlertDialog.BUTTON_NEUTRAL,"Choose key file",(d,w)->{Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(intent,205);});
        onGlassDialogShow(prompt,d->prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String key=field.getText().toString().trim();try{if(vip)com.kvpn.vip.DeviceVip.activation(key);else VlessProfile.parse(key);}catch(Exception error){field.setError(error.getMessage());return;}prompt.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);io.execute(()->{try{if(vip)new com.kvpn.vip.DeviceVip(this).activate(key,"client",null);else new ProfileStore(this,"vless_import").save(key);getSharedPreferences("settings",0).edit().putBoolean("vip_mode",vip).putBoolean("lightway_mode",false).putBoolean("vless_terms_accepted",false).putBoolean("vless_public_mode",false).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",true).putBoolean("outline_mode",false).putBoolean("vless_mode",true).apply();runOnUiThread(()->{prompt.dismiss();picker.dismiss();render();});}catch(Exception error){runOnUiThread(()->{prompt.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);field.setError(vip?"VIP activation failed: "+hideVipAddress(error.getMessage()):"Could not save the key securely. Try again.");});}});}));prompt.show();SoftGlassDrawable.dialog(prompt,dark,getResources().getDisplayMetrics().density);prompt.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void outlineConsent(){glassDialogs().setTitle("Free Shadowsocks · VPNBook")
        .setMessage("VPNBook is an independent free provider, not the Outline Foundation or Cloudflare. Its public keys can rotate or stop working. The free service is for personal use only. VPNBook says it logs your source IP and connection time and deletes connection logs weekly. Your traffic uses VPNBook servers; encrypted HTTPS remains encrypted to the destination. Country lookup uses ipwho.is through the VPN. K VPN refreshes keys from the provider over HTTPS. On blocked networks, a previously consented personal WARP profile may carry the Shadowsocks connection while the final exit remains the provider. Existing WARP profiles are kept.")
        .setNeutralButton("Provider & privacy",(d,w)->open(OutlineProvider.PRIVACY)).setNegativeButton("Cancel",null)
        .setPositiveButton("Agree & connect",(d,w)->{getSharedPreferences("settings",0).edit().putBoolean("outline_terms_accepted",true).apply();requestConnection();}).show();}
    private void outlineMenu(){outlineMenu(false);}
    private void outlineMenu(boolean refresh){
        outlinePickerShowing=true;settingsPageShowing=false;
        if(vpn.busy()){notice("Disconnect first","Disconnect before changing VPN servers.");return;}
        LinearLayout panel=column();panel.setBackground(new NetworkBackdrop(this,dark,BG));Dialog dialog=newInlinePage();dialog.setContentView(panel);networkPicker=dialog;
        LinearLayout header=row();header.addView(text("Free Shadowsocks",16,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));TextView close=text("×",25,MUTED,false);center(close);close.setContentDescription("Close Shadowsocks chooser");close.setOnClickListener(v->dialog.dismiss());TextView add=text("＋",24,MUTED,false);center(add);add.setContentDescription("Paste VPNBook access key");add.setTooltipText("Paste a key copied from VPNBook on another network");add.setOnClickListener(v->pasteOutlineKey(dialog));header.addView(add,new LinearLayout.LayoutParams(dp(48),dp(44)));header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(44)));panel.addView(header);
        LinearLayout serverBody=column();panel.addView(serverBody,new LinearLayout.LayoutParams(-1,0,1));java.util.concurrent.Future<?>[] providerTask={null};populateOutline(dialog,serverBody,refresh,providerTask);dialog.setOnDismissListener(d->{if(providerTask[0]!=null)providerTask[0].cancel(true);});showFullPicker(dialog,panel);
    }
    private void populateOutline(Dialog dialog,LinearLayout panel,boolean refresh,java.util.concurrent.Future<?>[] providerTask){
        TextView source=text("Loading…",11,MUTED,false);source.setPadding(0,dp(6),0,dp(6));source.setOnClickListener(v->{if(providerTask[0]!=null)providerTask[0].cancel(true);panel.removeAllViews();populateOutline(dialog,panel,true,providerTask);});panel.addView(source);
        FrameLayout area=new FrameLayout(this);area.setBackgroundColor(android.graphics.Color.TRANSPARENT);panel.addView(area,new LinearLayout.LayoutParams(-1,0,1));ListView list=new ListView(this);list.setDivider(null);TcpQuality quality=qualitySession(list);area.addView(list,new FrameLayout.LayoutParams(-1,-1));
        ProgressBar spinner=new ProgressBar(this);spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(dark?0xFF7DB8FF:0xFF2563EB));FrameLayout.LayoutParams spinnerSize=new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.CENTER);area.addView(spinner,spinnerSize);
        TextView provider=text("Provider & privacy ↗",11,MUTED,false);provider.setPadding(dp(4),dp(12),dp(4),dp(12));provider.setOnClickListener(v->open(OutlineProvider.PRIVACY));
        java.util.List<OutlineServer> servers=new java.util.ArrayList<>();list.setOnItemClickListener((parent,view,position,id)->{if(vpn.busy()||position<0||position>servers.size())return;String host=position==0?"AUTO":servers.get(position-1).host;chooseNetwork(()->{getSharedPreferences("settings",0).edit().putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",true).putBoolean("outline_mode",true).putBoolean("vless_mode",false).putString("outline_server",host).putString("outline_country",position==0?"AUTO":servers.get(position-1).country).apply();dialog.dismiss();render();});});


        providerTask[0]=io.submit(()->{try{OutlineProvider.Result result=OutlineProvider.load(this,refresh);runOnUiThread(()->{if(isFinishing()||isDestroyed()||!dialog.isShowing())return;spinner.setVisibility(View.GONE);servers.addAll(result.servers);java.util.List<String> labels=new java.util.ArrayList<>();labels.add("⚡ Auto");for(OutlineServer server:servers)labels.add(ExitCountry.label(server.country)+" · "+server.host.split("\\.")[0]);list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){@Override public View getView(int position,View recycled,android.view.ViewGroup parent){if(position>0){OutlineServer server=servers.get(position-1);quality.request(server.host,()->TcpQuality.measure(server.host,server.port),()->runOnUiThread(()->{if(!quality.closed()&&dialog.isShowing())notifyDataSetChanged();}));}return qualityRow(labels.get(position),position==0?null:quality.value(servers.get(position-1).host));}});source.setText("Refresh countries");});}catch(Exception error){runOnUiThread(()->{if(isFinishing()||isDestroyed()||!dialog.isShowing())return;spinner.setVisibility(View.GONE);source.setText("Provider unreachable. Tap here to retry, or refresh keys while WARP is connected.");});}});
    }
    private void pasteOutlineKey(Dialog picker){
        picker.dismiss();
        EditText field=new EditText(this);field.setHint("ss:// access key from VPNBook");field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);field.setSingleLine(false);field.setMinLines(2);field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);LinearLayout content=column();content.setPadding(dp(20),dp(8),dp(20),dp(8));content.addView(field);
        glassDialogs().setTitle("VPNBook access key").setMessage("Copy a current public key from VPNBook on a working network. Only supported VPNBook servers are accepted. Your WARP profiles are kept.").setView(content).setNegativeButton("Cancel",null).setPositiveButton("Save key",(d,w)->{String key=field.getText().toString();io.execute(()->{try{OutlineProvider.importKey(this,key);runOnUiThread(()->{if(isFinishing()||isDestroyed())return;picker.dismiss();outlineMenu();});}catch(Exception error){runOnUiThread(()->notice("Key not added","Use a valid current VPNBook ss:// access key."));}});}).show();
    }
    private void speedTest(){if(speedTestDialog!=null)speedTestDialog.close();speedTestDialog=new SpeedTestDialog(this,vpn);speedTestDialog.show();}
    private void showHomePage(){retirePicker();settingsPageShowing=false;buildUi();render();}
    @Override public void onBackPressed(){if(networkPicker instanceof InlinePage&&networkPicker.isShowing()){navigatePage("Home",networkPicker);return;}if(settingsPageShowing){navigatePage("Home",null);return;}super.onBackPressed();}
    private void settings(){
        retirePicker();settingsPageShowing=true;
        LinearLayout page=column();page.setBackground(new NetworkBackdrop(this,dark,BG));page.setPadding(dp(12),dp(4),dp(12),dp(4));
        LinearLayout header=row();ImageButton back=iconButton(R.drawable.ic_arrow_back,"Back to Home");back.setOnClickListener(v->navigatePage("Home",null));header.addView(back,new LinearLayout.LayoutParams(dp(44),dp(48)));header.addView(text("Settings",18,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));page.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);LinearLayout content=column();content.setPadding(dp(4),dp(8),dp(4),dp(12));scroll.addView(content);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout connection=settingsGroup(content,"Connection");settingsRow(connection,"Connection profile",R.drawable.ic_network_cloud,()->profileMenu());settingsRow(connection,"Endpoint & route",R.drawable.ic_network_dns,()->endpointDialog());
        LinearLayout tools=settingsGroup(content,"App & tools");settingsRow(tools,ispEnabled?"Turn off ISP details":"Show ISP details",R.drawable.ic_isp,()->{if(ispEnabled)setIsp(false);else enableIsp();});settingsRow(tools,"Check for updates",R.drawable.ic_update_notification,()->checkUpdates(true));settingsRow(tools,"Refresh Shadowsocks keys",R.drawable.ic_network_plane,()->outlineMenu(true));settingsRow(tools,"Internet speed test",R.drawable.ic_speed_test,()->speedTest());
        LinearLayout help=settingsGroup(content,"Help");settingsRow(help,"First connection setup",R.drawable.ic_connection_error,()->notice("First connection setup","The first connection finds a working WARP route, creates your device's personal profile, then reconnects and verifies that new profile.\n\nLater connections reuse the encrypted profile and saved endpoint, so they are faster. Timing also depends on your network."));settingsRow(help,"About & privacy",R.drawable.ic_network_lock,()->about());
        page.addView(navigationBar("Settings",null));applyPageInsets(page);setContentView(page);page.requestApplyInsets();
    }
    private LinearLayout settingsGroup(LinearLayout parent,String title){
        TextView label=text(title,11,MUTED,true);label.setPadding(dp(12),dp(12),dp(12),dp(8));parent.addView(label);LinearLayout card=column();card.setBackground(vipCardSurface(false));card.setPadding(dp(4),dp(4),dp(4),dp(4));parent.addView(card,new LinearLayout.LayoutParams(-1,-2));return card;
    }
    private void settingsRow(LinearLayout parent,String title,int drawable,Runnable action){
        LinearLayout row=row();row.setPadding(dp(12),0,dp(12),0);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(networkCountrySurface(false));row.setFocusable(true);row.setContentDescription(title);ImageView icon=new ImageView(this);icon.setImageResource(drawable);icon.setImageTintList(android.content.res.ColorStateList.valueOf(MUTED));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams iconSize=new LinearLayout.LayoutParams(dp(20),dp(20));iconSize.setMarginEnd(dp(12));row.addView(icon,iconSize);TextView caption=text(title,13,TEXT,true);row.addView(caption,new LinearLayout.LayoutParams(0,-2,1));row.addView(networkChevron(false),new LinearLayout.LayoutParams(dp(28),dp(48)));parent.addView(row,new LinearLayout.LayoutParams(-1,dp(52)));row.setOnClickListener(v->action.run());
    }
    private void profileMenu(){
        if(vpn.busy()||vpn.status==VpnController.Status.CONNECTED||provisioning){notice("Disconnect first","Disconnect K VPN before changing your profile or route.");return;}
        glassDialogs().setTitle(vpn.store.usingDefault()?"Built-in Free WARP · selected":"Imported configuration · selected")
            .setItems(new String[]{"Use built-in Free WARP (default)", "Import a WireGuard .conf file", "Paste a WARP configuration"},(d,which)->{
                if(which==0){vpn.store.useDefault();getSharedPreferences("settings",0).edit().putBoolean("auto_mode",false).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",false).apply();render();}else if(which==1){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,202);}else pasteDialog();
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
        EditText field=new EditText(this);field.setTextColor(TEXT);field.setBackground(SoftGlassDrawable.field(dark,getResources().getDisplayMetrics().density,22));field.setHintTextColor(MUTED);field.setHint("[Interface]\nPrivateKey = …\nAddress = …\n\n[Peer]\n…");field.setMinLines(7);field.setMaxLines(12);field.setGravity(Gravity.TOP);field.setTextSize(12);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        glassDialogs().setTitle("Paste WARP .conf").setView(field).setNegativeButton("Cancel",null).setPositiveButton("Import",(d,w)->{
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
        String normalized=ConfigTools.normalize(raw);validate(normalized);vpn.store.saveImported(normalized);getSharedPreferences("settings",0).edit().putBoolean("auto_mode",false).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",false).apply();
        runOnUiThread(()->{if(isFinishing()||isDestroyed())return;provisioning=false;render();notice("Profile imported","Profile saved securely, including WARP reserved bytes when present. Amnezia extensions are not supported. Tap Connect to verify WARP access on your network.");});
    }
    private void endpointDialog(){
        if(vpn.status==VpnController.Status.CONNECTED||vpn.busy()){notice("Disconnect first","Disconnect before changing the route.");return;}
        if(!vpn.store.exists()){profileMenu();return;}
        EditText field=new EditText(this);field.setTextColor(TEXT);field.setBackground(SoftGlassDrawable.field(dark,getResources().getDisplayMetrics().density,22));field.setSingleLine(true);field.setHint("host:port");
        io.execute(()->{try{String endpoint=ConfigTools.endpoint(vpn.store.load());runOnUiThread(()->field.setText(endpoint));}catch(Exception ignored){}});
        CheckBox automatic=new CheckBox(this);automatic.setText(R.string.auto_route);automatic.setTextColor(TEXT);automatic.setChecked(getSharedPreferences("settings",0).getBoolean("auto_endpoint",true));
        LinearLayout content=column();content.setPadding(dp(24),dp(8),dp(24),dp(8));content.addView(field);gap(content,10);content.addView(automatic);
        AlertDialog dialog=glassDialogs().setTitle("Endpoint & route").setView(content).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        onGlassDialogShow(dialog,d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String endpoint=field.getText().toString().trim();if(!ConfigTools.validEndpoint(endpoint)){field.setError("Use host:port (port 1–65535)");return;}
            boolean auto=automatic.isChecked();
            io.execute(()->{try{vpn.store.save(ConfigTools.withEndpoint(vpn.store.load(),endpoint));getSharedPreferences("settings",0).edit().putBoolean("auto_endpoint",auto).apply();runOnUiThread(()->{dialog.dismiss();notice("Route saved","K VPN will verify WARP connectivity before showing Connected.");});}catch(Exception e){runOnUiThread(()->notice("Could not save","Import your WARP profile again."));}});
        }));dialog.show();SoftGlassDrawable.dialog(dialog,dark,getResources().getDisplayMetrics().density);
    }
    private void about(){
        glassDialogs().setTitle("K VPN · "+BuildConfig.VERSION_NAME)
            .setMessage("DNS-only mode sends system DNS queries to Cloudflare over HTTPS. Ordinary traffic keeps its original route and IP. Android Private DNS or apps with their own DNS may bypass it. DNS-only does not hide your IP or change your country.\n\nIndependent Android WARP / VPN Gate / Shadowsocks / VLESS / Tor client using WireGuard and sing-box 1.14.8 (GPLv3+). Not affiliated with Cloudflare or the Outline Foundation.\n\nFree WARP is built in. Temporary shared setup routes are used only to create your device's own profile, then the app switches to that personal profile. If a saved built-in profile fails across routes, automatic recovery checks setup routes, creates one replacement and saves it only after verification. Registration retries have a 30-minute cooldown. Imported profiles are never automatically replaced.\n\nPersonal and imported profiles are encrypted with Android Keystore and excluded from backups.\n\nThe country display makes one HTTPS request per connection to ipwho.is through the VPN. That service sees the VPN exit IP. IP-based country estimates may differ between websites and are not the physical server location.\n\nImported VLESS + REALITY keys are stored encrypted in a separate no-backup slot. Their server operator sets privacy and availability policies; K VPN does not supply a VLESS server.\n\nNo ads, analytics or developer account. Cloudflare processes VPN traffic under its own policies. WARP Connected means an HTTPS trace confirmed WARP. Free VPN Connected means HTTPS worked through the app VPN network. VPN Gate mode uses volunteer servers with connection logs for 3+ months and packet-header logs for 2+ weeks. Free Shadowsocks uses VPNBook public servers for personal use; VPNBook says connection IP/time logs are deleted weekly. Keys can rotate; provider access is not guaranteed. Keys are cached encrypted separately from WARP profiles. If the provider site is blocked, refresh keys through a working WARP connection in Settings, or paste a current VPNBook key. Available countries and speed vary. Changing the underlying network may require reconnecting. No always-on kill switch is promised.")
            .setPositiveButton("Done",null).setNegativeButton("Licenses",(d,w)->glassDialogs().setTitle("Open-source licenses").setItems(new String[]{"K VPN · GPL-3.0-or-later","Tor Android · BSD notices","Tor · component licenses"},(l,which)->{String file=which==0?"GPL-3.0.txt":which==1?"Tor-Android-LICENSE.txt":"Tor-LICENSE.txt";try(InputStream input=getAssets().open(file)){notice("Open-source license",new String(Streams.read(input,131072),StandardCharsets.UTF_8));}catch(IOException error){open("https://github.com/focuseyes1989-debug/kvpn");}}).setNegativeButton("Close",null).show()).setNeutralButton("Cloudflare privacy",(d,w)->open("https://www.cloudflare.com/application/privacypolicy/")).show();
    }
    private void refreshUpdateNotification(){
        if(updateNotification==null)return;
        String version=availableUpdate!=null?availableUpdate.version:getSharedPreferences("settings",0).getString("update_available_version","");boolean newer=false;try{newer=!version.isEmpty()&&UpdatePolicy.compareVersions(version,BuildConfig.VERSION_NAME)>0;}catch(Exception ignored){}
        updateNotification.setVisibility(newer?View.VISIBLE:View.GONE);updateNotification.setImageTintList(android.content.res.ColorStateList.valueOf(dark?0xff7db8ff:0xff245c93));String label=newer?"Update "+version+" available. Download and install":"App updates";updateNotification.setContentDescription(label);updateNotification.setTooltipText(label);
    }
    private void checkUpdates(boolean manual){
        if(checkingUpdate||downloadingUpdate){if(manual)notice("Update in progress","Please wait for the current update operation.");return;}
        checkingUpdate=true;if(manual)android.widget.Toast.makeText(this,"Checking GitHub for updates…",android.widget.Toast.LENGTH_SHORT).show();
        io.execute(()->{
            try{AppUpdater.Release release=AppUpdater.latest();boolean newer=UpdatePolicy.compareVersions(release.version,BuildConfig.VERSION_NAME)>0;
                getSharedPreferences("settings",0).edit().putLong("update_checked_at",System.currentTimeMillis()).putString("update_available_version",newer?release.version:"").apply();
                runOnUiThread(()->{if(isFinishing()||isDestroyed())return;checkingUpdate=false;availableUpdate=newer?release:null;
                    refreshUpdateNotification();
                    if(manual){if(newer)showUpdate(release);else notice("You're up to date","K VPN "+BuildConfig.VERSION_NAME+" is the latest stable version.");}
                });
            }catch(Exception error){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;checkingUpdate=false;if(manual)glassDialogs().setTitle("Update check unavailable").setMessage("Check your internet connection and try again. You can also download the latest APK from GitHub Releases.").setPositiveButton("GitHub Releases",(d,w)->open(AppUpdater.RELEASES)).setNegativeButton("Close",null).show();});}
        });
    }
    private void showUpdate(AppUpdater.Release release){
        if(release==null)return;
        glassDialogs().setTitle("K VPN "+release.version+" is available")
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
            glassDialogs().setTitle("Allow K VPN updates")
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
    private void notice(String title,String message){if(!isFinishing()&&!isDestroyed())glassDialogs().setTitle(title).setMessage(message).setPositiveButton("OK",null).show();}
}
