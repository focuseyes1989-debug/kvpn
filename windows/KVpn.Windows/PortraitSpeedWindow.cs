using System.Diagnostics;
using System.Net.Http;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
namespace KVpn.Windows;
public sealed class PortraitSpeedWindow:Window {
    readonly TextBlock value=new(){Text="—",FontSize=76,FontWeight=FontWeights.Light,TextAlignment=TextAlignment.Center};
    readonly TextBlock message=new(){Text="Uses up to 8 MB",FontSize=11,TextAlignment=TextAlignment.Center,TextWrapping=TextWrapping.Wrap};
    readonly HeaderIcon icon=new(){Kind="refresh",Width=25,Height=25};readonly Button action=new();CancellationTokenSource? stop;
    public PortraitSpeedWindow(MainWindow owner,bool preview){
        Owner=owner;Title="Speed test";Width=340;Height=330;ResizeMode=ResizeMode.NoResize;ShowInTaskbar=false;WindowStartupLocation=WindowStartupLocation.CenterOwner;Background=owner.Background;Foreground=owner.Foreground;Resources.MergedDictionaries.Add(owner.Resources);
        var root=new Grid{Margin=new Thickness(22)};root.RowDefinitions.Add(new RowDefinition{Height=new GridLength(35)});root.RowDefinitions.Add(new RowDefinition());root.RowDefinitions.Add(new RowDefinition{Height=new GridLength(58)});root.RowDefinitions.Add(new RowDefinition{Height=new GridLength(30)});
        root.Children.Add(new TextBlock{Text="Speed test",FontSize=18,FontWeight=FontWeights.SemiBold});var metric=new StackPanel{VerticalAlignment=VerticalAlignment.Center};metric.Children.Add(value);metric.Children.Add(new TextBlock{Text="Mbps",FontSize=17,HorizontalAlignment=HorizontalAlignment.Center});Grid.SetRow(metric,1);root.Children.Add(metric);
        action.Content=icon;action.Style=(Style)owner.Resources["HeaderIconButton"];action.Width=48;action.Height=48;action.HorizontalAlignment=HorizontalAlignment.Center;action.IsEnabled=!preview;action.ToolTip="Start / stop speed test";System.Windows.Automation.AutomationProperties.SetName(action,"Start speed test");action.Click+=async(_,_)=>{if(stop!=null){stop.Cancel();return;}await Run();};Grid.SetRow(action,2);root.Children.Add(action);Grid.SetRow(message,3);root.Children.Add(message);GlassTheme.Wrap(this,root);Closed+=(_,_)=>stop?.Cancel();
    }
    async Task Run(){
        var cancellation=new CancellationTokenSource(TimeSpan.FromSeconds(12));stop=cancellation;icon.Kind="pause";value.Text="0";message.Text="";long bytes=0;var watch=Stopwatch.StartNew();long painted=0;
        try{
            using var client=new HttpClient(new SocketsHttpHandler{UseProxy=false,ConnectTimeout=TimeSpan.FromSeconds(8)});using var response=await client.GetAsync("https://speed.cloudflare.com/__down?bytes=8388608",HttpCompletionOption.ResponseHeadersRead,cancellation.Token);response.EnsureSuccessStatusCode();using var stream=await response.Content.ReadAsStreamAsync(cancellation.Token);byte[] buffer=new byte[32768];int n;
            watch.Restart();while(bytes<8388608&&watch.Elapsed.TotalSeconds<6&&(n=await stream.ReadAsync(buffer,cancellation.Token))>0){bytes+=n;if(watch.ElapsedMilliseconds-painted>180){painted=watch.ElapsedMilliseconds;value.Text=(bytes*8d/Math.Max(.05,watch.Elapsed.TotalSeconds)/1e6).ToString("0.#");}}
        }catch(OperationCanceledException){}catch(HttpRequestException){message.Text="Speed test unavailable on this route.";}catch(System.IO.IOException){message.Text="Connection interrupted. Try again.";}
        finally{if(bytes>0)value.Text=(bytes*8d/Math.Max(.05,watch.Elapsed.TotalSeconds)/1e6).ToString("0.#");else value.Text="—";stop=null;cancellation.Dispose();icon.Kind="refresh";}
    }
}
