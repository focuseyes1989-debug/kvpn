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
    private readonly VpnController vpn=new();private readonly DispatcherTimer timer=new(){Interval=TimeSpan.FromSeconds(1)};private bool closing;
    public MainWindow(bool autoConnect){InitializeComponent();ApplyTheme();vpn.Changed+=()=>Dispatcher.InvokeAsync(Render);timer.Tick+=(_,_)=>{vpn.CheckAlive();Render();};timer.Start();SourceInitialized+=(_,_)=>ApplyCaption();Closing+=OnClosing;Loaded+=async(_,_)=>{Render();if(autoConnect)await StartConnection();};}
    private static bool Administrator()=>new WindowsPrincipal(WindowsIdentity.GetCurrent()).IsInRole(WindowsBuiltInRole.Administrator);
    private void ThemeClick(object sender,RoutedEventArgs e){vpn.Preferences.Dark=!vpn.Preferences.Dark;vpn.Preferences.Save();ApplyTheme();Render();}
    private void ApplyTheme(){bool dark=vpn.Preferences.Dark;foreach(var pair in new[]{("Bg",dark?"#0B1018":"#F5F7FA"),("Card",dark?"#141D28":"#FFFFFF"),("Ink",dark?"#F4F6F8":"#17212E"),("Muted",dark?"#8B99AA":"#526173")})Resources[pair.Item1]=new SolidColorBrush((Color)ColorConverter.ConvertFromString(pair.Item2));ThemeButton.Content=dark?"☀":"☾";Power.Dark=dark;Power.InvalidateVisual();ApplyCaption();}
    [DllImport("dwmapi.dll")]static extern int DwmSetWindowAttribute(IntPtr hwnd,int attribute,ref int value,int size);
    private void ApplyCaption(){var handle=new WindowInteropHelper(this).Handle;if(handle!=IntPtr.Zero){int dark=vpn.Preferences.Dark?1:0;DwmSetWindowAttribute(handle,20,ref dark,4);}}
    private void Render(){if(closing)return;bool up=vpn.Status==VpnController.State.Connected,busy=vpn.Busy,dark=vpn.Preferences.Dark;var accent=new SolidColorBrush((Color)ColorConverter.ConvertFromString(busy?(dark?"#7DB8FF":"#2563EB"):up?(dark?"#39E58C":"#087A45"):(dark?"#FFA0A8":"#B54752")));Power.Status=vpn.Status;Power.InvalidateVisual();System.Windows.Automation.AutomationProperties.SetName(Power,busy?"Cancel connection":up?"Disconnect VPN":"Connect VPN");Logo.Background=accent;StatusLabel.Foreground=accent;StatusLabel.Text=busy?"●  CONNECTING":up?"●  WARP VERIFIED":vpn.Status==VpnController.State.Error?"●  CONNECTION FAILED":"●  NOT CONNECTED";Heading.Text=busy?"Connecting…":up?"Connected":"Your connection.";MessageLabel.Text=vpn.Message;RouteLabel.Text=up||busy?vpn.Endpoint:"Automatic route · WireGuard";LocationLabel.Text=up?vpn.Location:"";DurationLabel.Text=up?"CONNECTED FOR  "+(DateTimeOffset.UtcNow-vpn.ConnectedAt).ToString(@"hh\:mm\:ss"):busy?"Keep K VPN open while connecting":"Tap to connect";ProfileLabel.Text=vpn.Preferences.Imported?"Imported configuration":"Built-in Free WARP · personal profile";}
    private async void PowerClick(object sender,RoutedEventArgs e){if(vpn.Busy||vpn.Status==VpnController.State.Connected){await vpn.Disconnect();return;}await StartConnection();}
    private async Task StartConnection(){
        if(!vpn.Preferences.TermsAccepted){if(MessageBox.Show(this,"K VPN is an independent client, not affiliated with Cloudflare. Free WARP uses Cloudflare's service terms and privacy policy. This PC gets its own profile, encrypted with Windows DPAPI. Country display contacts ipwho.is through the VPN.\n\nConnect and accept Cloudflare's terms?", "Free WARP",MessageBoxButton.OKCancel)!=MessageBoxResult.OK)return;vpn.Preferences.TermsAccepted=true;vpn.Preferences.Save();}
        if(!Administrator()){try{var info=new ProcessStartInfo(Environment.ProcessPath!){UseShellExecute=true,Verb="runas",WorkingDirectory=AppContext.BaseDirectory};info.ArgumentList.Add("--connect");Process.Start(info);Close();}catch(Win32Exception){MessageBox.Show(this,"Windows administrator permission is needed to create the VPN interface. You can try Connect again.","K VPN");}return;}
        await vpn.Connect();
    }
    private void SettingsClick(object sender,RoutedEventArgs e){var menu=new System.Windows.Controls.ContextMenu();void Add(string title,Action action){var item=new System.Windows.Controls.MenuItem{Header=title};item.Click+=(_,_)=>{try{action();}catch(Exception error){MessageBox.Show(this,error is IOException or FormatException?error.Message:"Could not change the profile.","K VPN");}};menu.Items.Add(item);}Add("Use built-in Free WARP",vpn.UseDefault);Add("Import WireGuard .conf…",()=>{var picker=new OpenFileDialog{Filter="WireGuard configuration (*.conf)|*.conf",CheckFileExists=true};if(picker.ShowDialog(this)==true){var file=new FileInfo(picker.FileName);if(file.Length>65536)throw new IOException("Profile is too large.");vpn.Import(File.ReadAllText(file.FullName));}});Add("Cloudflare terms",()=>Open("https://www.cloudflare.com/application/terms/"));Add("About & privacy",()=>MessageBox.Show(this,"K VPN Windows 1.0.0\nIndependent Free WARP client using sing-box 1.14.8 (GPLv3+). Personal/imported profiles are encrypted locally with Windows DPAPI. No developer analytics. Setup routes create a separate personal profile. Country lookup uses ipwho.is through WARP.\n\nClosing K VPN disconnects the tunnel. No always-on kill switch. Windows 10/11 x64.","K VPN"));menu.PlacementTarget=SettingsButton;menu.IsOpen=true;}
    private void ReleasesClick(object sender,RoutedEventArgs e)=>Open("https://github.com/focuseyes1989-debug/kvpn/releases/tag/windows-v1.0.0");
    private static void Open(string url)=>Process.Start(new ProcessStartInfo(url){UseShellExecute=true});
    private void OnClosing(object? sender,CancelEventArgs e){closing=true;timer.Stop();vpn.Dispose();}
}
