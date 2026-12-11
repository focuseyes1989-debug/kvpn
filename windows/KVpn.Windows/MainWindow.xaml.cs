using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Windows;
using System.Windows.Interop;
using System.Windows.Media;
using System.Windows.Threading;
using Microsoft.Win32;
namespace KVpn.Windows;
public partial class MainWindow:Window {
    private readonly VpnController vpn=new();private readonly DispatcherTimer timer=new(){Interval=TimeSpan.FromSeconds(1)};private bool closing,checkingUpdate,allowExit,cleanedUp,trayNoticeShown;
    private TrayController? tray;
    public MainWindow(bool autoConnect){InitializeComponent();UpdateButton.Content="v"+WindowsUpdater.DisplayVersion+" · Check for updates";ApplyTheme();tray=new TrayController(this,()=>PowerClick(this,new RoutedEventArgs()),()=>{_ = CheckUpdates(true);},ExitApplication);vpn.Changed+=()=>Dispatcher.InvokeAsync(Render);timer.Tick+=(_,_)=>{vpn.CheckAlive();Render();};timer.Start();SourceInitialized+=(_,_)=>ApplyCaption();Closing+=OnClosing;Loaded+=async(_,_)=>{Render();if(autoConnect)await StartConnection();if(DateTimeOffset.UtcNow.ToUnixTimeSeconds()-vpn.Preferences.UpdateCheckedAt>86400)_=CheckUpdates(false);};}
    private static bool Administrator()=>new WindowsPrincipal(WindowsIdentity.GetCurrent()).IsInRole(WindowsBuiltInRole.Administrator);
    private void ThemeClick(object sender,RoutedEventArgs e){vpn.Preferences.Dark=!vpn.Preferences.Dark;vpn.Preferences.Save();ApplyTheme();Render();}
    private void ApplyTheme(){bool dark=vpn.Preferences.Dark;foreach(var pair in new[]{("Bg",dark?"#0B1018":"#F5F7FA"),("Card",dark?"#141D28":"#FFFFFF"),("Ink",dark?"#F4F6F8":"#17212E"),("Muted",dark?"#A6B4C6":"#526173"),("BadgeBg",dark?"#153C30":"#E5F4EB"),("BadgeInk",dark?"#79E4AA":"#17653E"),("Action",dark?"#8CB8FF":"#2563EB"),("ActionInk",dark?"#10213D":"#FFFFFF")})Resources[pair.Item1]=new SolidColorBrush((Color)ColorConverter.ConvertFromString(pair.Item2));Resources["IconHover"]=new SolidColorBrush((Color)ColorConverter.ConvertFromString(dark?"#202D3D":"#E5EAF0"));Resources["IconPressed"]=new SolidColorBrush((Color)ColorConverter.ConvertFromString(dark?"#2B3C51":"#D4DDE7"));ThemeIcon.Kind=dark?"sun":"moon";ThemeIcon.InvalidateVisual();SettingsIcon.InvalidateVisual();string themeLabel=dark?"Switch to light theme":"Switch to dark theme";ThemeButton.ToolTip=themeLabel;System.Windows.Automation.AutomationProperties.SetName(ThemeButton,themeLabel);Power.Dark=dark;Power.InvalidateVisual();ApplyCaption();}
    [DllImport("dwmapi.dll")]static extern int DwmSetWindowAttribute(IntPtr hwnd,int attribute,ref int value,int size);
    private void ApplyCaption(){var handle=new WindowInteropHelper(this).Handle;if(handle!=IntPtr.Zero){int dark=vpn.Preferences.Dark?1:0;DwmSetWindowAttribute(handle,20,ref dark,4);}}
    private void Render(){if(closing)return;tray?.Update(vpn.Status,IsEnabled);if(!IsVisible)return;bool up=vpn.Status==VpnController.State.Connected,busy=vpn.Busy,dark=vpn.Preferences.Dark;var accent=new SolidColorBrush((Color)ColorConverter.ConvertFromString(busy?(dark?"#7DB8FF":"#2563EB"):up?(dark?"#39E58C":"#087A45"):(dark?"#FFA0A8":"#B54752")));Power.Status=vpn.Status;Power.InvalidateVisual();System.Windows.Automation.AutomationProperties.SetName(Power,busy?"Cancel connection":up?"Disconnect VPN":"Connect VPN");Logo.Background=accent;StatusLabel.Foreground=accent;StatusLabel.Text=busy?"●  CONNECTING":up?(vpn.Preferences.FreeVpn?"●  VPN VERIFIED":"●  WARP VERIFIED"):vpn.Status==VpnController.State.Error?"●  CONNECTION FAILED":"●  NOT CONNECTED";Heading.Text=busy?"Connecting…":up?"Connected":"Your connection.";MessageLabel.Text=vpn.Message;SelectedFlag.Visibility=vpn.Preferences.FreeVpn&&!vpn.Preferences.FreeAuto?Visibility.Visible:Visibility.Collapsed;if(vpn.Preferences.FreeVpn)SelectedFlag.Source=NetworkDialog.Flag(vpn.Preferences.FreeCountry)?.Source;NetworkLabel.Text=vpn.Preferences.FreeVpn?vpn.Preferences.FreeAuto?"Auto · Best available":"Free VPN · "+new System.Globalization.RegionInfo(vpn.Preferences.FreeCountry).EnglishName:"WARP network";RouteLabel.Text=up||busy?vpn.Endpoint:vpn.Preferences.FreeVpn?"Choose country · OpenVPN":"Automatic route · WireGuard";LocationLabel.Text=up?vpn.Location:"";DurationLabel.Text=up?"CONNECTED FOR  "+(DateTimeOffset.UtcNow-vpn.ConnectedAt).ToString(@"hh\:mm\:ss"):busy?"Keep K VPN open while connecting":"Tap to connect";ProfileLabel.Text=vpn.Preferences.FreeVpn?"VPN Gate · community servers":vpn.Preferences.Imported?"Imported configuration":"Built-in WARP · personal profile";}
    private async void PowerClick(object sender,RoutedEventArgs e){if(vpn.Busy||vpn.Status==VpnController.State.Connected){await vpn.Disconnect();return;}await StartConnection();}
    private async Task StartConnection(){
        if(vpn.Preferences.FreeVpn&&!vpn.Preferences.FreeTermsAccepted){if(MessageBox.Show(this,"Free VPN uses VPN Gate volunteer servers. Availability and speed vary. VPN Gate retains connection logs for at least 3 months; volunteer servers retain packet-header logs for at least 2 weeks. Your source IP and connection details may be logged. This is not a no-logs VPN. Selected country is the directory location; IP geolocation may differ. Country lookup contacts ipwho.is through the VPN.\n\nUse this community VPN? Policy: https://www.vpngate.net/en/about_abuse.aspx","Free VPN privacy",MessageBoxButton.OKCancel)!=MessageBoxResult.OK)return;vpn.Preferences.FreeTermsAccepted=true;vpn.Preferences.Save();}
        if(!vpn.Preferences.FreeVpn&&!vpn.Preferences.TermsAccepted){if(MessageBox.Show(this,"K VPN is an independent client, not affiliated with Cloudflare. Free WARP uses Cloudflare's service terms and privacy policy. This PC gets its own profile, encrypted with Windows DPAPI. Country display contacts ipwho.is through the VPN.\n\nConnect and accept Cloudflare's terms?", "Free WARP",MessageBoxButton.OKCancel)!=MessageBoxResult.OK)return;vpn.Preferences.TermsAccepted=true;vpn.Preferences.Save();}
        if(!Administrator()){try{var info=new ProcessStartInfo(Environment.ProcessPath!){UseShellExecute=true,Verb="runas",WorkingDirectory=AppContext.BaseDirectory};info.ArgumentList.Add("--connect");Process.Start(info);ExitApplication();}catch(Win32Exception){MessageBox.Show(this,"Windows administrator permission is needed to create the VPN interface. You can try Connect again.","K VPN");}return;}
        await vpn.Connect();
    }
    private void NetworkClick(object sender,RoutedEventArgs e){if(vpn.Busy||vpn.Status==VpnController.State.Connected){MessageBox.Show(this,"Disconnect before choosing another network.","K VPN");return;}var picker=new NetworkDialog(this,vpn.Preferences);if(picker.ShowDialog()==true)vpn.SelectMode(picker.Free,picker.Country,picker.Automatic);Render();}
    private void SettingsClick(object sender,RoutedEventArgs e){var menu=new System.Windows.Controls.ContextMenu();void Add(string title,Action action){var item=new System.Windows.Controls.MenuItem{Header=title};item.Click+=(_,_)=>{try{action();}catch(Exception error){MessageBox.Show(this,error is IOException or FormatException?error.Message:"Could not change the profile.","K VPN");}};menu.Items.Add(item);}Add("Use built-in Free WARP",vpn.UseDefault);Add("Import WireGuard .conf…",()=>{var picker=new OpenFileDialog{Filter="WireGuard configuration (*.conf)|*.conf",CheckFileExists=true};if(picker.ShowDialog(this)==true){var file=new FileInfo(picker.FileName);if(file.Length>65536)throw new IOException("Profile is too large.");vpn.Import(File.ReadAllText(file.FullName));}});Add("Check for updates",()=>{_ = CheckUpdates(true);});Add("Cloudflare terms",()=>Open("https://www.cloudflare.com/application/terms/"));Add("About & privacy",()=>MessageBox.Show(this,"K VPN Windows "+WindowsUpdater.DisplayVersion+"\nIndependent WARP / VPN Gate client using sing-box 1.14.8 (GPLv3+). Personal/imported profiles are encrypted locally with Windows DPAPI. No developer analytics. Setup routes create a separate personal profile. Country lookup uses ipwho.is through the VPN. Free VPN uses volunteer VPN Gate servers, which retain connection logs for 3+ months and packet-header logs for 2+ weeks.\n\nClose (×) hides K VPN to the system tray and keeps its VPN active. Use tray Exit to disconnect and quit. No always-on kill switch. Windows 10/11 x64.","K VPN"));Add("Exit K VPN",ExitApplication);menu.PlacementTarget=SettingsButton;menu.IsOpen=true;}
    private async void UpdatesClick(object sender,RoutedEventArgs e)=>await CheckUpdates(true);
    private async Task CheckUpdates(bool manual){
        if(checkingUpdate){if(manual)MessageBox.Show(this,"An update check is already running.","K VPN");return;}
        checkingUpdate=true;
        try{
            var release=await WindowsUpdater.Latest(CancellationToken.None);if(closing)return;
            vpn.Preferences.UpdateCheckedAt=DateTimeOffset.UtcNow.ToUnixTimeSeconds();vpn.Preferences.Save();
            bool newer=release!=null&&release.Version>WindowsUpdater.CurrentVersion;
            UpdateBanner.Visibility=newer?Visibility.Visible:Visibility.Collapsed;if(newer)UpdateBanner.Content="Windows "+release!.Version.ToString(3)+" is available · Update";
            if(manual){if(newer)new UpdateDialog(this,release!).ShowDialog();else MessageBox.Show(this,"K VPN Windows "+WindowsUpdater.DisplayVersion+" is up to date.","K VPN");}
        }catch(Exception){if(manual&&!closing)MessageBox.Show(this,"Could not check Windows updates. Check your internet connection and try again. You can also download from the K VPN website.","Update check unavailable");}
        finally{checkingUpdate=false;}
    }
    private static void Open(string url)=>Process.Start(new ProcessStartInfo(url){UseShellExecute=true});
    public void ShowFromTray(){
        if(closing)return;ShowInTaskbar=true;Show();if(WindowState==WindowState.Minimized)WindowState=WindowState.Normal;Activate();Render();
        foreach(Window owned in OwnedWindows)if(owned.IsVisible)owned.Activate();
    }
    public void AllowSessionExit(){allowExit=true;}
    public void ExitForUpdate()=>ExitApplication();
    public void ExitApplication(){allowExit=true;Application.Current.Shutdown();}
    public void Cleanup(){if(cleanedUp)return;cleanedUp=true;closing=true;timer.Stop();tray?.Dispose();tray=null;vpn.Dispose();}
    private void OnClosing(object? sender,CancelEventArgs e){
        if(!allowExit){e.Cancel=true;Hide();ShowInTaskbar=false;if(!trayNoticeShown){trayNoticeShown=true;tray?.ShowBackgroundNotice();}return;}
        Cleanup();
    }
}
