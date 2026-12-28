using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
namespace KVpn.Windows;
internal sealed class ConnectionErrorWindow:Window {
 internal ConnectionErrorWindow(Window owner,string message){Owner=owner;Title="Connection failed";Width=330;SizeToContent=SizeToContent.Height;MaxHeight=Math.Max(250,SystemParameters.WorkArea.Height-40);ResizeMode=ResizeMode.NoResize;WindowStartupLocation=WindowStartupLocation.CenterOwner;ShowInTaskbar=false;Background=owner.Background;Foreground=owner.Foreground;Resources.MergedDictionaries.Add(owner.Resources);
  var body=new StackPanel{Margin=new Thickness(20)};var header=new StackPanel{Orientation=Orientation.Horizontal,Margin=new Thickness(0,0,0,12)};header.Children.Add(new HeaderIcon{Kind="error",Width=23,Height=23,Foreground=new SolidColorBrush(Color.FromRgb(194,74,88)),Margin=new Thickness(0,0,10,0)});header.Children.Add(new TextBlock{Text="Couldn't connect",FontSize=18,FontWeight=FontWeights.SemiBold,VerticalAlignment=VerticalAlignment.Center});body.Children.Add(header);
  body.Children.Add(new ScrollViewer{MaxHeight=200,VerticalScrollBarVisibility=ScrollBarVisibility.Auto,Content=new TextBlock{Text=message,FontSize=13,TextWrapping=TextWrapping.Wrap,Foreground=(Brush)owner.Resources["Muted"],LineHeight=20}});
  var ok=new Button{Content="OK",HorizontalContentAlignment=HorizontalAlignment.Center,IsDefault=true,IsCancel=true,Height=40,Margin=new Thickness(0,18,0,0),Style=DialogTextAction.Style(),HorizontalAlignment=HorizontalAlignment.Right};ok.Click+=(_,_)=>Close();body.Children.Add(ok);GlassTheme.Wrap(this,body);Loaded+=(_,_)=>ok.Focus();
 }
}
