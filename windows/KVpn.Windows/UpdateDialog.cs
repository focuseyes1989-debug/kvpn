using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
namespace KVpn.Windows;
public sealed class UpdateDialog:Window {
    private readonly CancellationTokenSource cancel=new();
    private bool downloading,installing;
    public UpdateDialog(MainWindow owner,WindowsRelease release){
        Owner=owner;Title="K VPN update";Width=420;SizeToContent=SizeToContent.Height;ResizeMode=ResizeMode.NoResize;WindowStartupLocation=WindowStartupLocation.CenterOwner;Background=owner.Background;Foreground=owner.Foreground;
        Resources.MergedDictionaries.Add(owner.Resources);GlassTheme.InstallStyles(Resources);var root=new StackPanel{Margin=new Thickness(24)};GlassTheme.Wrap(this,root);
        var heading=new TextBlock{Text="Windows "+release.Version.ToString(3)+" is available",FontSize=20,FontWeight=FontWeights.SemiBold,Foreground=Foreground,TextWrapping=TextWrapping.Wrap};root.Children.Add(heading);
        var status=new TextBlock{Text=$"Installed: {WindowsUpdater.DisplayVersion}\nDownload: {release.Size/1_000_000d:0.0} MB\n\nYour profiles and theme will be kept. The VPN will disconnect and K VPN will restart to finish installation.",Margin=new Thickness(0,12,0,18),Foreground=Foreground,TextWrapping=TextWrapping.Wrap};root.Children.Add(status);
        var progress=new ProgressBar{Minimum=0,Maximum=100,Height=7,Visibility=Visibility.Collapsed};root.Children.Add(progress);
        var buttons=new StackPanel{Orientation=Orientation.Horizontal,HorizontalAlignment=HorizontalAlignment.Right,Margin=new Thickness(0,18,0,0)};root.Children.Add(buttons);
        var later=new Button{Content="Later",Padding=new Thickness(14,8,14,8),Margin=new Thickness(0,0,8,0)};var install=new Button{Content="Download & install",Padding=new Thickness(14,8,14,8),IsDefault=true};DialogTextAction.Apply(later);DialogTextAction.Apply(install);buttons.Children.Add(later);buttons.Children.Add(install);
        later.Click+=(_,_)=>{if(downloading){cancel.Cancel();later.IsEnabled=false;}else Close();};
        Closing+=(_,e)=>{if(installing)e.Cancel=true;else if(downloading){cancel.Cancel();e.Cancel=true;}};
        Closed+=(_,_)=>cancel.Dispose();
        install.Click+=async(_,_)=>{
            if(downloading||installing||owner.IsPreview)return;downloading=true;install.IsEnabled=false;later.Content="Cancel";progress.Visibility=Visibility.Visible;status.Text="Downloading the verified Windows update…";
            try{
                string cache=await WindowsUpdater.Download(release,new Progress<int>(value=>{progress.Value=value;status.Text="Downloading… "+value+"%";}),cancel.Token);
                downloading=false;installing=true;later.IsEnabled=false;status.Text="Download verified. Preparing installation…";progress.IsIndeterminate=true;
                using var helper=await WindowsUpdater.PrepareInstaller(cache,release);
                File.WriteAllText(Path.Combine(cache,"apply-approved"),"install");
                installing=false;Close();owner.ExitForUpdate();
            }catch(Exception error){
                downloading=installing=false;later.Content="Close";later.IsEnabled=true;install.Visibility=Visibility.Collapsed;progress.IsIndeterminate=false;
                status.Text=error is OperationCanceledException?"Update canceled. Your installed app was kept.":error is IOException?error.Message:"Could not download or install the update. Your installed app was kept. Check your internet connection and try again.";
            }
        };
    }
}
