using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
namespace KVpn.Windows;

public partial class MainWindow {
    readonly IspSlot originalIsp=new(),exitIsp=new();
    long nextIspCheck;
    DateTimeOffset ispSession;
    string physical="";
    private void IspClick(object sender,RoutedEventArgs e){
        if(IsPreview)return;
        if(!vpn.Preferences.IspEnabled){ToggleIsp();return;}
        RenderIsp(true);
    }
    private void ToggleIsp(){
        if(IsPreview)return;
        bool enable=!vpn.Preferences.IspEnabled;
        if(enable){var consent=new TextMessageWindow(this,"IPinfo sees your public IP before connection and the VPN exit IP when connected. Locations are approximate. Times measure HTTPS response, including setup. If your router uses a VPN, its exit may appear as your original ISP. Results stay in memory. Turn off in Settings.","Show ISP details?",MessageBoxButton.OKCancel,"Enable");consent.ShowDialog();if(consent.Result!=MessageBoxResult.OK)return;}
        vpn.Preferences.IspEnabled=enable;vpn.Preferences.Save();
        originalIsp.Reset();exitIsp.Reset();nextIspCheck=0;
        if(selectedPage==3)Navigate(3,true);
        Render();
    }
    void FitIspPanel(bool enabled){
        var rows=HomeContent.RowDefinitions;
        SwitchArea.MaxHeight=enabled?213:92;
        rows[1].Height=new GridLength(enabled?56:66);
        rows[3].Height=new GridLength(enabled?26:56);
        rows[4].Height=new GridLength(enabled?60:70);
        rows[5].Height=new GridLength(enabled?76:86);
    }
    private void RenderIsp(bool refresh=false){
        if(IsPreview)return;
        bool enabled=vpn.Preferences.IspEnabled;
        if(enabled!=(IspPanel.Visibility==Visibility.Visible))FitIspPanel(enabled);
        IspPanel.Visibility=enabled?Visibility.Visible:Visibility.Collapsed;
        LocationRow.Visibility=enabled?Visibility.Collapsed:Visibility.Visible;
        IspIcon.Kind=enabled?"refresh":"network";
        IspHeader.ToolTip=enabled?"Refresh ISP information":"Enable ISP information";
        if(!enabled){IspHeaderLabel.Text="ISP";FillIsp(null,null,"","",true);return;}
        bool up=vpn.Status==VpnController.State.Connected;
        if(!up||ispSession!=vpn.ConnectedAt){exitIsp.Reset();ispSession=vpn.ConnectedAt;}
        if(!vpn.Busy&&(refresh||Environment.TickCount64>=nextIspCheck)){
            nextIspCheck=Environment.TickCount64+5000;
            if(!up){
                physical=IspSlot.PhysicalLink();
                _=originalIsp.Check(physical,null,false,refresh);
            }else if(vpn.Mode!="dns"){
                _=exitIsp.Check(vpn.Mode,vpn.IspPort,vpn.Mode=="lightway",refresh);
            }
        }
        IspHeaderLabel.Text=originalIsp.Data?.Provider??"ISP";
        string direct=originalIsp.Loading?"Checking…":up?"Check before connecting":"Unavailable";
        string via=vpn.Busy?"Connecting…":!up?"Not connected":vpn.Mode=="dns"?"DNS only · Same IP":exitIsp.Loading?"Checking…":"Unavailable";
        FillIsp(originalIsp.Data,exitIsp.Data,direct,via,vpn.PrivateOutline||vpn.Mode is "vip" or "lightway" or "psiphon" or "openvpn-private" or "openvpn-managed");
    }
    private async Task PrepareOriginalIsp(){
        if(!vpn.Preferences.IspEnabled)return;
        physical=IspSlot.PhysicalLink();
        var lookup=originalIsp.Check(physical,null,false,false);
        await Task.WhenAny(lookup,Task.Delay(3500));
        if(originalIsp.Loading)originalIsp.Reset();
    }
    void FillIsp(IspSample? original,IspSample? exit,string direct,string via,bool hide){
        void Fill(TextBlock provider,TextBlock meta,TextBlock place,TextBlock ip,IspSample? sample,string fallback,bool hidden){
            provider.Text=sample?.Provider??fallback;meta.Text=sample?.Meta??"";
            place.Text=sample?.Place??"";ip.Text=sample?.IpLabel(hidden)??"";
            foreach(var label in new[]{provider,place,ip})label.ToolTip=label.Text;
            meta.ToolTip="HTTPS response time to IPinfo";
        }
        Fill(OriginalProvider,OriginalMeta,OriginalPlace,OriginalIp,original,direct,false);
        Fill(ExitProvider,ExitMeta,ExitPlace,ExitAddress,exit,via,hide);
    }
    internal void PreviewIsp(VpnController.State state){
        if(!IsPreview)return;
        FitIspPanel(true);
        IspPanel.Visibility=Visibility.Visible;LocationRow.Visibility=Visibility.Collapsed;
        IspHeaderLabel.Text="Example Telecom";
        FillIsp(new IspSample("Example Telecom Limited","AS64500","MM · Myawaddy","192.0.2.12",88),
            state==VpnController.State.Connected?new IspSample("Example Hosting","AS64501","SG · Singapore","192.0.2.5",145):null,
            "",state==VpnController.State.Connecting?"Connecting…":"Not connected",true);
    }
}
