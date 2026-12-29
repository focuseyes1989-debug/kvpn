using System.IO;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
namespace KVpn.Windows;
internal static class ConnectionUiPreview {
 internal static void Run(){
  string folder=Path.Combine(AppContext.BaseDirectory,"ui-previews");Directory.CreateDirectory(folder);var owner=new MainWindow(false,true);new System.Windows.Interop.WindowInteropHelper(owner).EnsureHandle();int captured=0;var homeBounds=new Dictionary<string,Rect>();
  void Save(FrameworkElement content,int width,int height,string name){content.Measure(new Size(width,height));content.Arrange(new Rect(0,0,width,height));content.UpdateLayout();var bitmap=new RenderTargetBitmap(width,height,96,96,PixelFormats.Pbgra32);bitmap.Render(content);var encoder=new PngBitmapEncoder();encoder.Frames.Add(BitmapFrame.Create(bitmap));using var output=File.Create(Path.Combine(folder,name+".png"));encoder.Save(output);captured++;}
  try{foreach(bool dark in new[]{false,true})foreach(var state in new[]{VpnController.State.Idle,VpnController.State.Connecting,VpnController.State.Connected}){
   owner.PreviewConnection(state,dark);owner.PreviewIsp(state);owner.PreviewLog(state);owner.PreviewPage(0);var content=(FrameworkElement)owner.Content;Save(content,360,710,$"{(dark?"dark":"light")}-{state}");
   Rect Bounds(string name){var e=(FrameworkElement)owner.FindName(name);return new Rect(e.TranslatePoint(new Point(),content),e.RenderSize);}
   foreach(string name in new[]{"Power","NetworkButton","TrafficCards","DownloadValue","UploadValue"}){var r=Bounds(name);if(r.Top<0||r.Bottom>710||r.Left<0||r.Right>360)throw new Exception("Connection UI clipped: "+name);}
   if(Bounds("LogPanel").Bottom>Bounds("IspPanel").Top+1)throw new Exception("Log overlaps ISP");
   if(Bounds("IspPanel").Bottom>Bounds("Power").Top)throw new Exception("ISP overlaps power");
   if(Bounds("Power").Bottom>Bounds("NetworkButton").Top)throw new Exception("Power overlaps network selector");
   foreach(string name in new[]{"Power","NetworkButton","TrafficCards"}){string key=dark+name;Rect current=Bounds(name);if(homeBounds.TryGetValue(key,out var expected)&&expected!=current)throw new Exception("Home control moved between states: "+name);homeBounds[key]=current;}
   if(state==VpnController.State.Idle){var dialog=new ConnectionErrorWindow(owner,"No working VPN route was found. Check your network or choose another VPN, then try again.");Save((FrameworkElement)dialog.Content,330,230,$"{(dark?"dark":"light")}-error");}
  }
  foreach(bool dark in new[]{false,true})foreach(int height in new[]{530,710}){
   owner.PreviewConnection(VpnController.State.Idle,dark);owner.PreviewIsp(VpnController.State.Idle);owner.PreviewLog(VpnController.State.Idle);Rect? nav=null;
   foreach(int index in new[]{0,1,2,3,1,2,0}){
    owner.PreviewPage(index);var content=(FrameworkElement)owner.Content;Save(content,360,height,$"{(dark?"dark":"light")}-page-{index}-{height}");var bar=(FrameworkElement)owner.FindName("Navigation");var bounds=new Rect(bar.TranslatePoint(new Point(),content),bar.RenderSize);
    if(nav.HasValue&&nav.Value!=bounds)throw new Exception("Navigation moved between pages");nav=bounds;
    if(bounds.Bottom>height||bounds.Left<0||bounds.Right>360)throw new Exception("Navigation clipped");if(owner.OwnedWindows.Cast<Window>().Any(w=>w.IsVisible))throw new Exception("Page opened a secondary window");
   }
  }
  owner.PreviewConnection(VpnController.State.Idle,false);owner.PreviewPage(1);owner.PreviewExpandedNetwork();Save((FrameworkElement)owner.Content,360,710,"light-networks-expanded");
  foreach(bool dark in new[]{false,true}){
   owner.PreviewConnection(VpnController.State.Idle,dark);string theme=dark?"dark":"light";
   var consent=new TextMessageWindow(owner,"Connect to the selected VPN? Existing profiles and settings are kept.","Connection notice",MessageBoxButton.OKCancel,"Agree & connect");Save((FrameworkElement)consent.Content,340,245,theme+"-text-consent");
   var notice=new TextMessageWindow(owner,"Your settings were kept. You can connect when ready.","Update complete",MessageBoxButton.OK);Save((FrameworkElement)notice.Content,340,210,theme+"-text-ok");
   var update=new UpdateDialog(owner,new WindowsRelease("windows-v99.0.0",new Version(99,0,0),"preview.zip",new Uri("https://github.com/focuseyes1989-debug/kvpn/releases/download/windows-v99.0.0/preview.zip"),120000000,new string('a',64)));Save((FrameworkElement)update.Content,380,320,theme+"-text-update");
   foreach(int action in new[]{0,1,2}){var check=new TextMessageWindow(owner,"Preview action check only.","Text actions",MessageBoxButton.OKCancel,"Agree & connect");check.Loaded+=(_,_)=>check.Dispatcher.BeginInvoke(new Action(()=>{if(action==0)check.Accept.RaiseEvent(new RoutedEventArgs(System.Windows.Controls.Button.ClickEvent));else if(action==1)check.CancelAction!.RaiseEvent(new RoutedEventArgs(System.Windows.Controls.Button.ClickEvent));else check.Close();}));check.ShowDialog();if(check.Result!=(action==0?MessageBoxResult.OK:MessageBoxResult.Cancel))throw new Exception("Dialog confirmation/cancel result changed");}
  }
  File.WriteAllText(Path.Combine(folder,"results.txt"),captured+" theme/state/dialog previews rendered; compact layout bounds passed.");}finally{owner.Cleanup();}
 }
}
