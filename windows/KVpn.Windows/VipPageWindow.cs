using System.IO;
using System.Text.Json.Nodes;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
namespace KVpn.Windows;

internal static class VipAccess {
    static DateTime changed;static bool loaded;static JsonObject? cached;
    internal static JsonObject? Read(){var stamp=File.GetLastWriteTimeUtc(Path.Combine(ProfileVault.DirectoryPath,"device-vip.secret"));if(!loaded||changed!=stamp){loaded=true;changed=stamp;try{cached=DeviceVip.Exists?DeviceVip.Load():null;}catch{cached=null;}}return cached;}
    internal static string State(JsonObject? account){
        if(account==null)return "Free";var k=account["license"];if(k==null)return "Unavailable";
        if(k["enabled"]?.GetValue<bool>()==false)return "Disabled";
        long expiry=k["expires"]?.GetValue<long>()??0;if(expiry>0&&DateTimeOffset.UtcNow.ToUnixTimeSeconds()>=expiry)return "Expired";
        long used=(k["up"]?.GetValue<long>()??0)+(k["down"]?.GetValue<long>()??0);if(k["quota"]!=null&&used>=k["quota"]!.GetValue<long>())return "Data limit reached";
        string state=k["status"]?.GetValue<string>()??"unavailable";return state=="active"?"Active":state.Replace('_',' ');
    }
    internal static string Bytes(long n)=>n>=1000000000?$"{n/1e9:0.#} GB":n>=1000000?$"{n/1e6:0.#} MB":$"{n/1e3:0.#} KB";
}

public sealed class VipPageWindow:Window {
    readonly VpnController vpn;readonly CancellationTokenSource stop=new();readonly Action changed;
    readonly TextBlock access=new(),details=new(),notice=new();readonly Button use=new(),refresh=new();JsonObject? account;
    public VipPageWindow(MainWindow owner,VpnController controller,Action onChanged){
        Owner=owner;vpn=controller;changed=onChanged;Title="VIP Private Server";Width=450;Height=Math.Min(590,SystemParameters.WorkArea.Height-30);MinWidth=350;MinHeight=440;WindowStartupLocation=WindowStartupLocation.CenterOwner;ShowInTaskbar=false;FontFamily=new("Segoe UI");FontSize=13;Background=(Brush)owner.Resources["Bg"];Foreground=(Brush)owner.Resources["Ink"];Resources.MergedDictionaries.Add(owner.Resources);
        var page=new DockPanel{Margin=new Thickness(20)};var heading=new DockPanel{Margin=new Thickness(0,0,0,18)};var back=new Button{Style=(Style)owner.Resources["HeaderIconButton"],Content=new HeaderIcon{Kind="back",Width=20,Height=20,Foreground=Foreground},ToolTip="Back"};back.Click+=(_,_)=>Close();DockPanel.SetDock(back,Dock.Left);heading.Children.Add(back);heading.Children.Add(new TextBlock{Text="VIP Private Server",FontSize=19,FontWeight=FontWeights.SemiBold,VerticalAlignment=VerticalAlignment.Center,Margin=new Thickness(8,0,0,0)});DockPanel.SetDock(heading,Dock.Top);page.Children.Add(heading);
        var body=new StackPanel();page.Children.Add(new ScrollViewer{Content=body,VerticalScrollBarVisibility=ScrollBarVisibility.Auto});GlassTheme.Wrap(this,page);
        body.Children.Add(new HeaderIcon{Kind="vip",Width=42,Height=42,Foreground=new SolidColorBrush((Color)ColorConverter.ConvertFromString(vpn.Preferences.Dark?"#F5C467":"#A36308")),HorizontalAlignment=HorizontalAlignment.Center});access.FontSize=22;access.FontWeight=FontWeights.SemiBold;access.TextAlignment=TextAlignment.Center;access.Margin=new Thickness(0,12,0,18);body.Children.Add(access);
        details.Foreground=(Brush)owner.Resources["Muted"];details.TextWrapping=TextWrapping.Wrap;details.LineHeight=25;body.Children.Add(new GlassSurface{CornerRadius=new CornerRadius(24),Padding=new Thickness(18,14,18,14),Child=details,Margin=new Thickness(0,0,0,16)});
        void Button(Button b,string text,RoutedEventHandler action){b.IsEnabled=!owner.IsPreview;b.Content=text;b.Style=(Style)owner.Resources["NetworkCardButton"];b.Margin=new Thickness(0,0,0,8);b.Click+=action;body.Children.Add(b);}
        Button(use,"Use VIP server",(_,_)=>{if(vpn.Busy||vpn.Status==VpnController.State.Connected){MessageBox.Show(this,"Disconnect before selecting your private server.","VIP");return;}vpn.SelectNetwork("vip");changed();Close();});
        Button(new Button(),"Import VIP key",(_,_)=>Import());Button(refresh,"Refresh access",async(_,_)=>await Refresh());
        notice.Foreground=(Brush)owner.Resources["Muted"];notice.FontSize=11;notice.TextWrapping=TextWrapping.Wrap;notice.Margin=new Thickness(0,8,0,0);body.Children.Add(notice);
        body.Children.Add(new TextBlock{Text="Private family access · One key, one device\nYour administrator manages expiry and total data allowance.",TextAlignment=TextAlignment.Center,TextWrapping=TextWrapping.Wrap,FontSize=11,Foreground=(Brush)owner.Resources["Muted"],Margin=new Thickness(0,14,0,0)});
        account=VipAccess.Read();Render();Loaded+=async(_,_)=>{if(!owner.IsPreview)await Refresh();};Closed+=(_,_)=>stop.Cancel();
    }
    void Render(){string state=VipAccess.State(account);access.Text=account==null?"No VIP access":"VIP · "+state;use.Visibility=account==null?Visibility.Collapsed:Visibility.Visible;use.IsEnabled=state=="Active"&&!(Owner is MainWindow main&&main.IsPreview);refresh.IsEnabled=account!=null&&!(Owner is MainWindow preview&&preview.IsPreview);
        if(account?["license"] is not JsonObject k){details.Text="Import the activation key supplied by your administrator to use your private server.";return;}
        long used=(k["up"]?.GetValue<long>()??0)+(k["down"]?.GetValue<long>()??0),expiry=k["expires"]?.GetValue<long>()??0;string until=expiry>0?DateTimeOffset.FromUnixTimeSeconds(expiry).ToLocalTime().ToString("d"):"—";
        details.Text=(k["name"]?.GetValue<string>()??"Private server")+"\nExpires  "+until+"\nUsed  "+VipAccess.Bytes(used)+(k["quota"]==null?" · Unlimited":" / "+VipAccess.Bytes(k["quota"]!.GetValue<long>())+"\nRemaining  "+VipAccess.Bytes(Math.Max(0,k["quota"]!.GetValue<long>()-used)))+"\nDevice locked · 1 device"+(vpn.Mode=="vip"?"\nSelected network":"");
    }
    async Task Refresh(){if(!DeviceVip.Exists)return;refresh.IsEnabled=false;notice.Text="Refreshing access…";try{account=await DeviceVip.Refresh(stop.Token);if(!IsVisible)return;notice.Text="";Render();changed();}catch(OperationCanceledException){}catch(DeviceVip.ApiException e)when(e.Status==403){if(!IsVisible)return;account?["license"]?.AsObject().Remove("enabled");if(account?["license"] is JsonObject k){k["enabled"]=false;DeviceVip.Save(account);}notice.Text="This device access was revoked. Ask your administrator to reset it.";Render();changed();}catch(Exception){if(IsVisible){notice.Text="Could not refresh. Showing saved details.";Render();}}}
    void Import(){
        if(vpn.Busy||vpn.Status==VpnController.State.Connected){MessageBox.Show(this,"Disconnect before importing a VIP key.","VIP");return;}
        var dialog=new Window{Owner=this,Title="Import VIP key",Width=400,Height=290,Background=Background,Foreground=Foreground,WindowStartupLocation=WindowStartupLocation.CenterOwner,ShowInTaskbar=false};var panel=new StackPanel{Margin=new Thickness(18)};panel.Children.Add(new TextBlock{Text="Paste your kvip:// activation key. First activation locks it to this device.",TextWrapping=TextWrapping.Wrap});var field=new PasswordBox{MaxLength=8192,Margin=new Thickness(0,14,0,14)};panel.Children.Add(field);var save=new Button{Content="Import"};panel.Children.Add(save);var error=new TextBlock{TextWrapping=TextWrapping.Wrap,Margin=new Thickness(0,10,0,0)};panel.Children.Add(error);dialog.Resources.MergedDictionaries.Add(Resources);GlassTheme.InstallStyles(dialog.Resources);GlassTheme.Wrap(dialog,panel);
        save.Click+=async(_,_)=>{save.IsEnabled=false;error.Text="Activating device…";try{await vpn.ImportVip(field.Password);account=DeviceVip.Load();Render();changed();dialog.Close();}catch(Exception e){error.Text="Activation failed: "+e.Message;save.IsEnabled=true;}};dialog.ShowDialog();
    }
}
