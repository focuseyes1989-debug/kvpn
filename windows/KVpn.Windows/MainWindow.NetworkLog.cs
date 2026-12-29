using System.Windows;
using System.Windows.Documents;
using System.Windows.Media;

namespace KVpn.Windows;

public partial class MainWindow {
    int logRevision=-1;
    bool? logDark;
    void RenderNetworkLog(){
        bool dark=vpn.Preferences.Dark;
        var (version,rows)=vpn.History.Read(logDark==dark?logRevision:-1);
        if(rows==null)return;
        bool follow=LogScroll.ScrollableHeight-LogScroll.VerticalOffset<3;
        logRevision=version;logDark=dark;
        NetworkLog.Inlines.Clear();
        foreach(var row in rows){
            if(NetworkLog.Inlines.Count>0)NetworkLog.Inlines.Add(new LineBreak());
            NetworkLog.Inlines.Add(new Run(row.Time+"  "){Foreground=(Brush)Resources["Muted"],FontFamily=new FontFamily("Consolas")});
            var ink=row.Level switch{
                NetworkHistory.Kind.Connected=>(Brush)Resources["BadgeInk"],
                NetworkHistory.Kind.Failed=>new SolidColorBrush(dark?Color.FromRgb(255,156,163):Color.FromRgb(168,32,49)),
                NetworkHistory.Kind.Retry=>(Brush)Resources["Action"],
                _=>(Brush)Resources["Ink"]
            };
            NetworkLog.Inlines.Add(new Run(row.Message){Foreground=ink});
        }
        if(rows.Length==0)NetworkLog.Inlines.Add(new Run("No connection events"){Foreground=(Brush)Resources["Muted"]});
        if(follow)LogScroll.ScrollToEnd();
    }
    internal void PreviewLog(VpnController.State state){
        if(!IsPreview)return;
        vpn.History.Clear();
        vpn.History.Observe(VpnController.State.Connecting,"vip","Connecting","");
        vpn.History.Observe(VpnController.State.Connecting,"vip","Verifying connection","");
        vpn.History.Observe(state,"vip","","");
        RenderNetworkLog();
    }
    void ClearLogClick(object sender,RoutedEventArgs e){vpn.History.Clear();RenderNetworkLog();}
}
