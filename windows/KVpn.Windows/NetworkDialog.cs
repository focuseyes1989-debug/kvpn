using System.Globalization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Imaging;
namespace KVpn.Windows;
public sealed class NetworkDialog:Window {
    public bool Free {get;private set;}public bool Automatic {get;private set;}public string Country {get;private set;}
    readonly ListBox list;readonly TextBlock status;readonly FrameworkElement loading;
    readonly CancellationTokenSource cancellation=new();
    bool refreshing,populating;string selected;
    public NetworkDialog(MainWindow owner,Preferences prefs){
        Owner=owner;Title="Choose network";Width=370;Height=510;MinWidth=340;MinHeight=420;
        WindowStartupLocation=WindowStartupLocation.CenterOwner;ShowInTaskbar=false;
        Background=(Brush)owner.Resources["Bg"];Foreground=(Brush)owner.Resources["Ink"];
        FontFamily=new FontFamily("Segoe UI");FontSize=13;Country=prefs.FreeCountry;selected=prefs.FreeAuto?"AUTO":Country;
        Resources.MergedDictionaries.Add(owner.Resources);
        var root=(Grid)XamlReader.Parse("""
<Grid xmlns="http://schemas.microsoft.com/winfx/2006/xaml/presentation" xmlns:x="http://schemas.microsoft.com/winfx/2006/xaml" Margin="18,16">
 <Grid.Resources>
  <Style TargetType="Button">
   <Setter Property="Foreground" Value="{DynamicResource Ink}"/><Setter Property="Background" Value="{DynamicResource Card}"/><Setter Property="Padding" Value="12,10"/><Setter Property="Cursor" Value="Hand"/>
   <Setter Property="Template"><Setter.Value><ControlTemplate TargetType="Button"><Border x:Name="Surface" Background="{TemplateBinding Background}" CornerRadius="10" Padding="{TemplateBinding Padding}" BorderThickness="1" BorderBrush="Transparent"><ContentPresenter HorizontalAlignment="Center" VerticalAlignment="Center"/></Border><ControlTemplate.Triggers>
    <Trigger Property="IsMouseOver" Value="True"><Setter TargetName="Surface" Property="Opacity" Value="0.85"/></Trigger>
    <Trigger Property="IsPressed" Value="True"><Setter TargetName="Surface" Property="Opacity" Value="0.65"/></Trigger>
    <Trigger Property="IsKeyboardFocused" Value="True"><Setter TargetName="Surface" Property="BorderBrush" Value="{DynamicResource Muted}"/></Trigger>
    <Trigger Property="IsEnabled" Value="False"><Setter Property="Opacity" Value="0.4"/></Trigger>
   </ControlTemplate.Triggers></ControlTemplate></Setter.Value></Setter>
  </Style>
  <Style TargetType="ListBoxItem"><Setter Property="HorizontalContentAlignment" Value="Stretch"/><Setter Property="Padding" Value="10,9"/><Setter Property="Margin" Value="3,2"/><Setter Property="Foreground" Value="{DynamicResource Ink}"/>
   <Setter Property="Template"><Setter.Value><ControlTemplate TargetType="ListBoxItem"><Border x:Name="Row" CornerRadius="8" Background="Transparent" Padding="{TemplateBinding Padding}"><ContentPresenter/></Border><ControlTemplate.Triggers>
    <Trigger Property="IsMouseOver" Value="True"><Setter TargetName="Row" Property="Background" Value="{DynamicResource IconHover}"/></Trigger>
    <Trigger Property="IsSelected" Value="True"><Setter TargetName="Row" Property="Background" Value="{DynamicResource IconPressed}"/></Trigger>
    <Trigger Property="IsKeyboardFocused" Value="True"><Setter TargetName="Row" Property="BorderBrush" Value="{DynamicResource Muted}"/><Setter TargetName="Row" Property="BorderThickness" Value="1"/></Trigger>
   </ControlTemplate.Triggers></ControlTemplate></Setter.Value></Setter>
  </Style>
 </Grid.Resources>
 <Grid.RowDefinitions><RowDefinition Height="Auto"/><RowDefinition Height="Auto"/><RowDefinition Height="*"/></Grid.RowDefinitions>
 <Button x:Name="Warp" HorizontalContentAlignment="Stretch" AutomationProperties.Name="Use WARP automatic location"><Grid><Grid.ColumnDefinitions><ColumnDefinition Width="*"/><ColumnDefinition Width="Auto"/></Grid.ColumnDefinitions><StackPanel><TextBlock Text="WARP" FontWeight="SemiBold" FontSize="14"/><TextBlock Text="Automatic location" FontSize="11" Foreground="{DynamicResource Muted}" Margin="0,3,0,0"/></StackPanel><TextBlock Grid.Column="1" Text="›" FontSize="22" VerticalAlignment="Center" Margin="100,0,0,0"/></Grid></Button>
 <StackPanel Grid.Row="1" Margin="1,16,1,10"><TextBlock Text="Free VPN" FontSize="17" FontWeight="SemiBold"/><TextBlock x:Name="Status" Text="Finding available countries…" FontSize="11" Foreground="{DynamicResource Muted}" TextWrapping="Wrap" Margin="0,4,0,0"/></StackPanel>
 <Border Grid.Row="2" Background="{DynamicResource Card}" CornerRadius="12" Padding="3"><Grid>
  <ListBox x:Name="Countries" Background="Transparent" BorderThickness="0" ScrollViewer.HorizontalScrollBarVisibility="Disabled" ScrollViewer.VerticalScrollBarVisibility="Auto" AutomationProperties.Name="Available countries"/>
  <StackPanel x:Name="Loading" VerticalAlignment="Center" HorizontalAlignment="Center" Width="180"><TextBlock Text="Loading countries" HorizontalAlignment="Center" Foreground="{DynamicResource Muted}" FontSize="12"/><ProgressBar IsIndeterminate="True" Height="3" Margin="10,12,10,0" Foreground="{DynamicResource Action}" Background="{DynamicResource Bg}" BorderThickness="0"/></StackPanel>
 </Grid></Border>
</Grid>
""");
        Content=root;list=(ListBox)root.FindName("Countries");status=(TextBlock)root.FindName("Status");loading=(FrameworkElement)root.FindName("Loading");
        ((Button)root.FindName("Warp")).Click+=(_,_)=>{Free=false;DialogResult=true;};
        list.SelectionChanged+=(_,_)=>{if(!populating&&list.SelectedItem is ListBoxItem item)selected=(string)item.Tag;};
        list.PreviewMouseLeftButtonUp+=(_,e)=>{if(e.OriginalSource is DependencyObject target&&ItemsControl.ContainerFromElement(list,target) is ListBoxItem item)CommitSelection(item);};
        list.KeyDown+=(_,e)=>{if(e.Key is System.Windows.Input.Key.Enter or System.Windows.Input.Key.Space&&list.SelectedItem is ListBoxItem item){e.Handled=true;CommitSelection(item);}};
        status.Cursor=System.Windows.Input.Cursors.Hand;status.ToolTip="Direct TCP samples do not measure VPN download speed. Click to test again.";status.MouseLeftButtonUp+=async(_,_)=>await Refresh();
        Loaded+=async(_,_)=>await Refresh();Closed+=(_,_)=>cancellation.Cancel();
    }
    public static Image? Flag(string code){try{return new Image{Source=new BitmapImage(new Uri("pack://application:,,,/Assets/Flags/"+code.ToLowerInvariant()+".png")),Width=24,Height=18,Margin=new Thickness(0,0,10,0)};}catch{return null;}}
    void CommitSelection(ListBoxItem item){
        if(!IsVisible||populating)return;Free=true;Automatic=(string)item.Tag=="AUTO";if(!Automatic)Country=(string)item.Tag;DialogResult=true;
    }
    void Populate(IReadOnlyList<GateServer> servers,GateQualityResult? quality){
        populating=true;
        try{
        if(list.SelectedItem is ListBoxItem current)selected=(string)current.Tag;
        list.Items.Clear();list.Items.Add(new ListBoxItem{Tag="AUTO",Content=new TextBlock{Text="⚡ Auto · Best available",FontWeight=FontWeights.SemiBold}});
        var groups=servers.GroupBy(x=>x.Country).OrderBy(group=>quality?.Best(group.Key,servers)??long.MaxValue).ThenBy(group=>new RegionInfo(group.Key).EnglishName);
        foreach(var group in groups){
            var row=new DockPanel{LastChildFill=true};var flag=Flag(group.Key);if(flag!=null){DockPanel.SetDock(flag,Dock.Left);row.Children.Add(flag);}
            int count=group.Count();long ms=quality?.Best(group.Key,servers)??long.MaxValue;string response=quality?.Label(group.Key,servers)??"Testing TCP…";
            bool dark=Color.Equals(((SolidColorBrush)Resources["Bg"]).Color,(Color)ColorConverter.ConvertFromString("#0B1018"));
            bool reachable=ms!=long.MaxValue;int strength=reachable?(ms<=150?4:ms<=300?2:1):0;
            var muted=(Brush)Resources["Muted"];var accent=reachable?new SolidColorBrush((Color)ColorConverter.ConvertFromString(ms<=150?(dark?"#39E58C":"#087A45"):ms<=300?(dark?"#FFBC66":"#A65D00"):(dark?"#FFA0A8":"#B54752"))):response=="TCP unreachable"?new SolidColorBrush((Color)ColorConverter.ConvertFromString(dark?"#FFA0A8":"#B54752")):muted;
            var details=new StackPanel{VerticalAlignment=VerticalAlignment.Center,HorizontalAlignment=HorizontalAlignment.Right};var signal=new StackPanel{Orientation=Orientation.Horizontal,HorizontalAlignment=HorizontalAlignment.Right,ToolTip="TCP response: green ≤150 ms; orange 151–300 ms; red >300 ms. Not mobile signal strength."};
            var bars=new StackPanel{Orientation=Orientation.Horizontal,Height=14,VerticalAlignment=VerticalAlignment.Center,Margin=new Thickness(0,0,5,0)};
            System.Windows.Automation.AutomationProperties.SetName(bars,reachable?(strength==4?"Good":strength==2?"Fair":"Slow")+" TCP response":"No TCP response sample");
            for(int i=0;i<4;i++)bars.Children.Add(new System.Windows.Shapes.Rectangle{Width=3,Height=4+i*3,RadiusX=1,RadiusY=1,VerticalAlignment=VerticalAlignment.Bottom,Margin=new Thickness(0,0,2,0),Fill=i<strength?accent:muted,Opacity=i<strength?1:.25});
            signal.Children.Add(bars);signal.Children.Add(new TextBlock{Text=response,FontSize=10,FontWeight=FontWeights.SemiBold,Foreground=accent});details.Children.Add(signal);
            details.Children.Add(new TextBlock{Text=count+" "+(count==1?"server":"servers"),TextAlignment=TextAlignment.Right,FontSize=10,Foreground=muted,Margin=new Thickness(0,3,0,0)});DockPanel.SetDock(details,Dock.Right);row.Children.Add(details);
            row.Children.Add(new TextBlock{Text=new RegionInfo(group.Key).EnglishName,FontWeight=FontWeights.Medium,VerticalAlignment=VerticalAlignment.Center,TextTrimming=TextTrimming.CharacterEllipsis,Margin=new Thickness(0,0,8,0)});
            list.Items.Add(new ListBoxItem{Content=row,Tag=group.Key});
        }
        foreach(ListBoxItem item in list.Items)if((string)item.Tag==selected){list.SelectedItem=item;break;}
        }finally{populating=false;}
    }
    async Task Refresh(){
        if(refreshing)return;refreshing=true;loading.Visibility=Visibility.Visible;status.Text="Loading directory…";
        try{
            var directory=await GateDirectory.Load(cancellation.Token);if(!IsVisible)return;
            Populate(directory.Servers,null);loading.Visibility=Visibility.Collapsed;status.Text="Testing TCP · "+directory.Source;
            var quality=await GateQuality.Scan(directory.Servers,null,cancellation.Token);if(!IsVisible)return;Populate(directory.Servers,quality);
            string? best=directory.Servers.Select(s=>s.Country).Distinct().OrderBy(code=>quality.Best(code,directory.Servers)).FirstOrDefault();
            string summary=best!=null&&quality.Best(best,directory.Servers)!=long.MaxValue?"Fastest TCP: "+new RegionInfo(best).EnglishName:"No TCP result · directory ranking";
            status.Text=summary+" · "+quality.CheckedAt.ToString("HH:mm")+" · Tap to retest";
        }catch(OperationCanceledException){}catch{if(IsVisible)status.Text="Countries unavailable. Tap to retry or use WARP.";}
        finally{loading.Visibility=Visibility.Collapsed;refreshing=false;}
    }
}
