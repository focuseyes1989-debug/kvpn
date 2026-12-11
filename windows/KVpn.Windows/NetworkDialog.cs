using System.Globalization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Imaging;
namespace KVpn.Windows;
public sealed class NetworkDialog:Window {
    public bool Free {get;private set;}public string Country {get;private set;}
    readonly ListBox list;readonly TextBlock status;readonly Button choose;readonly FrameworkElement loading;
    readonly CancellationTokenSource cancellation=new();
    public NetworkDialog(MainWindow owner,Preferences prefs){
        Owner=owner;Title="Choose network";Width=370;Height=510;MinWidth=340;MinHeight=420;
        WindowStartupLocation=WindowStartupLocation.CenterOwner;ShowInTaskbar=false;
        Background=(Brush)owner.Resources["Bg"];Foreground=(Brush)owner.Resources["Ink"];
        FontFamily=new FontFamily("Segoe UI");FontSize=13;Country=prefs.FreeCountry;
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
 <Grid.RowDefinitions><RowDefinition Height="Auto"/><RowDefinition Height="Auto"/><RowDefinition Height="*"/><RowDefinition Height="Auto"/><RowDefinition Height="Auto"/></Grid.RowDefinitions>
 <Button x:Name="Warp" HorizontalContentAlignment="Stretch" AutomationProperties.Name="Use WARP automatic location"><Grid><Grid.ColumnDefinitions><ColumnDefinition Width="*"/><ColumnDefinition Width="Auto"/></Grid.ColumnDefinitions><StackPanel><TextBlock Text="WARP" FontWeight="SemiBold" FontSize="14"/><TextBlock Text="Automatic location" FontSize="11" Foreground="{DynamicResource Muted}" Margin="0,3,0,0"/></StackPanel><TextBlock Grid.Column="1" Text="›" FontSize="22" VerticalAlignment="Center" Margin="100,0,0,0"/></Grid></Button>
 <StackPanel Grid.Row="1" Margin="1,16,1,10"><TextBlock Text="Free VPN" FontSize="17" FontWeight="SemiBold"/><TextBlock x:Name="Status" Text="Finding available countries…" FontSize="11" Foreground="{DynamicResource Muted}" TextWrapping="Wrap" Margin="0,4,0,0"/></StackPanel>
 <Border Grid.Row="2" Background="{DynamicResource Card}" CornerRadius="12" Padding="3"><Grid>
  <ListBox x:Name="Countries" Background="Transparent" BorderThickness="0" ScrollViewer.HorizontalScrollBarVisibility="Disabled" ScrollViewer.VerticalScrollBarVisibility="Auto" AutomationProperties.Name="Available countries"/>
  <StackPanel x:Name="Loading" VerticalAlignment="Center" HorizontalAlignment="Center" Width="180"><TextBlock Text="Loading countries" HorizontalAlignment="Center" Foreground="{DynamicResource Muted}" FontSize="12"/><ProgressBar IsIndeterminate="True" Height="3" Margin="10,12,10,0" Foreground="{DynamicResource Action}" Background="{DynamicResource Bg}" BorderThickness="0"/></StackPanel>
 </Grid></Border>
 <TextBlock Grid.Row="3" Text="Volunteer servers · availability varies. Connection logs are retained. Location is approximate." Foreground="{DynamicResource Muted}" FontSize="10" TextWrapping="Wrap" Margin="2,10,2,10"/>
 <Button Grid.Row="4" x:Name="Choose" Content="Choose a country" Background="{DynamicResource Action}" Foreground="{DynamicResource ActionInk}" IsEnabled="False"/>
</Grid>
""");
        Content=root;list=(ListBox)root.FindName("Countries");status=(TextBlock)root.FindName("Status");choose=(Button)root.FindName("Choose");loading=(FrameworkElement)root.FindName("Loading");
        ((Button)root.FindName("Warp")).Click+=(_,_)=>{Free=false;DialogResult=true;};
        choose.Click+=(_,_)=>{if(list.SelectedItem is ListBoxItem item){Free=true;Country=(string)item.Tag;DialogResult=true;}};
        list.SelectionChanged+=(_,_)=>{choose.IsEnabled=list.SelectedItem!=null;choose.Content=list.SelectedItem is ListBoxItem item?"Use "+new RegionInfo((string)item.Tag).EnglishName:"Choose a country";};
        Loaded+=async(_,_)=>await Refresh();Closed+=(_,_)=>cancellation.Cancel();
    }
    public static Image? Flag(string code){try{return new Image{Source=new BitmapImage(new Uri("pack://application:,,,/Assets/Flags/"+code.ToLowerInvariant()+".png")),Width=24,Height=18,Margin=new Thickness(0,0,10,0)};}catch{return null;}}
    async Task Refresh(){try{
        var servers=await GateDirectory.Fetch(cancellation.Token);if(!IsVisible)return;
        foreach(var group in servers.GroupBy(x=>x.Country).OrderBy(x=>new RegionInfo(x.Key).EnglishName)){
            var row=new DockPanel{LastChildFill=true};var flag=Flag(group.Key);if(flag!=null){DockPanel.SetDock(flag,Dock.Left);row.Children.Add(flag);}
            int count=group.Count();var countLabel=new TextBlock{Text=count+" "+(count==1?"server":"servers"),FontSize=11,Foreground=(Brush)Resources["Muted"],VerticalAlignment=VerticalAlignment.Center};DockPanel.SetDock(countLabel,Dock.Right);row.Children.Add(countLabel);
            row.Children.Add(new TextBlock{Text=new RegionInfo(group.Key).EnglishName,FontWeight=FontWeights.Medium,VerticalAlignment=VerticalAlignment.Center,TextTrimming=TextTrimming.CharacterEllipsis,Margin=new Thickness(0,0,8,0)});
            var item=new ListBoxItem{Content=row,Tag=group.Key};list.Items.Add(item);if(group.Key==Country)list.SelectedItem=item;
        }
        status.Text=servers.Count>0?list.Items.Count+" countries · select one below":"No servers available. You can still use WARP.";
    }catch(OperationCanceledException){}catch{if(IsVisible)status.Text="Countries unavailable. Reopen to retry or use WARP.";}
    finally{loading.Visibility=Visibility.Collapsed;}}
}
