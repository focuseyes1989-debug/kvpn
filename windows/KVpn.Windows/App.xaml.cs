using System.Windows;
namespace KVpn.Windows;
public partial class App:Application {
    private System.Threading.Mutex? single;
    private System.Threading.EventWaitHandle? showSignal;
    private System.Threading.RegisteredWaitHandle? showWait;
    private const string ShowEvent="Local\\KVpn.Windows.Show";
    protected override void OnStartup(StartupEventArgs e){
        base.OnStartup(e);
        ShutdownMode=ShutdownMode.OnExplicitShutdown;
        SessionEnding+=(_,_)=>{if(MainWindow is MainWindow window)window.AllowSessionExit();};
        if(e.Args.Length==2&&e.Args[0]=="--managed-lightway-manager-test"){try{System.Threading.Tasks.Task.Run(()=>ManagedLightwayTests.ManagerKey(e.Args[1])).GetAwaiter().GetResult();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"managed-lightway-manager-error.txt"),error.GetType().Name+": "+error.Message);Shutdown(1);}return;}
        if(e.Args.Length==2&&e.Args[0]=="--managed-lightway-test"){try{System.Threading.Tasks.Task.Run(()=>ManagedLightwayTests.Live(e.Args[1])).GetAwaiter().GetResult();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"managed-lightway-test-error.txt"),error.GetType().Name+": "+error.Message);Shutdown(1);}return;}
        if(e.Args.Length==2&&(e.Args[0]=="--lightway-test"||e.Args[0]=="--lightway-probe")){try{System.Threading.Tasks.Task.Run(()=>LightwayTests.Live(e.Args[1],e.Args[0]=="--lightway-test")).GetAwaiter().GetResult();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"lightway-test-error.txt"),error.GetType().Name+": "+error.Message);Shutdown(1);}return;}
        if(e.Args.Length==2&&e.Args[0]=="--device-vip-self-test"){try{System.Threading.Tasks.Task.Run(()=>DeviceVipTests.Live(e.Args[1])).GetAwaiter().GetResult();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"device-vip-live-failure.txt"),error.ToString());Shutdown(1);}return;}
        if(e.Args.Length==2&&e.Args[0]=="--managed-psiphon-proxy-test"){try{System.Threading.Tasks.Task.Run(()=>ManagedPsiphonTests.Proxy(e.Args[1])).GetAwaiter().GetResult();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"managed-psiphon-proxy-failure.txt"),error.GetType().Name+": "+(error is System.IO.IOException?error.Message:"Private test failed; credentials not logged."));Shutdown(1);}return;}
        if(e.Args.Length==2&&e.Args[0]=="--psiphon-test"){try{System.Threading.Tasks.Task.Run(()=>PsiphonTests.Live(e.Args[1])).GetAwaiter().GetResult();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"psiphon-live-failure.txt"),"Private Psiphon diagnostic failed: "+error.GetType().Name+". No credentials logged.");Shutdown(1);}return;}
        if(e.Args.Length==2&&e.Args[0]=="--vip-self-test"){try{System.Threading.Tasks.Task.Run(()=>VipTests.Live(e.Args[1])).GetAwaiter().GetResult();Shutdown(0);}catch{System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"vip-live-failure.txt"),"VIP key/server did not verify. No system routes or preferences were changed.");Shutdown(1);}return;}
        if(e.Args.Contains("--dns-self-test")){try{System.Threading.Tasks.Task.Run(DnsOnlyTests.Live).GetAwaiter().GetResult();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"dns-live-failure.txt"),error.GetType().Name+": "+error.Message);Shutdown(1);}return;}
        if(e.Args.Contains("--tor-windows-validation")){try{System.Threading.Tasks.Task.Run(async()=>{await TorSpeedTests.Run(true);await TorSystemTests.Run();}).GetAwaiter().GetResult();Shutdown(0);}catch{Shutdown(1);}return;}
        if(e.Args.Length==2&&e.Args[0]=="--tor-speed-test"&&(e.Args[1]=="direct"||e.Args[1]=="warp")){try{System.Threading.Tasks.Task.Run(()=>TorSpeedTests.Run(e.Args[1]=="warp")).GetAwaiter().GetResult();Shutdown(0);}catch{Shutdown(1);}return;}
        if(e.Args.Contains("--tor-self-test")){try{System.Threading.Tasks.Task.Run(TorTests.Live).GetAwaiter().GetResult();Shutdown(0);}catch{System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"tor-live-failure.txt"),"Tor proxy did not verify on the current connection. No system routes or preferences were changed.");Shutdown(1);}return;}
        if(e.Args.Contains("--proxy-self-test")){try{System.Threading.Tasks.Task.Run(ProxyTests.Live).GetAwaiter().GetResult();Shutdown(0);}catch{System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"proxy-live-failure.txt"),"Public proxy check did not verify. No system routes or preferences were changed.");Shutdown(1);}return;}
        if(e.Args.Length==2&&e.Args[0]=="--apply-update"){
            try{System.Threading.Tasks.Task.Run(()=>UpdateInstaller.Apply(e.Args[1])).GetAwaiter().GetResult();Shutdown(0);}
            catch(Exception error){try{string cache=WindowsUpdater.CachePath(System.IO.Path.GetDirectoryName(System.IO.Path.GetFullPath(e.Args[1]))!);System.IO.File.WriteAllText(System.IO.Path.Combine(cache,"installer-error.txt"),error.Message);}catch{}Shutdown(1);}return;
        }
        if(e.Args.Contains("--first-setup-proxy-test")){try{System.Threading.Tasks.Task.Run(WarpFirstSetupLive.Run).GetAwaiter().GetResult();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"first-setup-live-failure.txt"),error.GetType().Name+": "+(error is System.IO.IOException?error.Message:"Diagnostic did not complete."));Shutdown(1);}return;}
        if(e.Args.Contains("--capture-connection-ui")){try{ConnectionUiPreview.Run();Shutdown(0);}catch(Exception error){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"connection-ui-preview-failure.txt"),error.ToString());Shutdown(1);}return;}
        if(e.Args.Contains("--self-test")){try{ProxyTests.Ui();System.Threading.Tasks.Task.Run(SelfTests.Run).GetAwaiter().GetResult();Shutdown(0);}catch(Exception x){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"self-test-failure.txt"),x.ToString());Shutdown(1);}return;}
        if(e.Args.Contains("--ui-preview")){var preview=new MainWindow(false,true){Title="K VPN · UI preview"};MainWindow=preview;preview.Show();return;}
        single=new System.Threading.Mutex(true,"Local\\KVpn.Windows",out bool fresh);
        if(!fresh){bool acquired=false;if(e.Args.Contains("--connect")){try{acquired=single.WaitOne(TimeSpan.FromSeconds(5));}catch(System.Threading.AbandonedMutexException){acquired=true;}}if(!acquired){try{using var signal=System.Threading.EventWaitHandle.OpenExisting(ShowEvent);signal.Set();}catch{TextMessageDialog.Show("K VPN is already running. Double-click its system tray icon to reopen it.","K VPN");}Shutdown();return;}}
        var window=new MainWindow(e.Args.Contains("--connect"));MainWindow=window;window.Show();
        showSignal=new System.Threading.EventWaitHandle(false,System.Threading.EventResetMode.AutoReset,ShowEvent);
        showWait=System.Threading.ThreadPool.RegisterWaitForSingleObject(showSignal,(_,_)=>{if(!Dispatcher.HasShutdownStarted)Dispatcher.InvokeAsync(window.ShowFromTray);},null,System.Threading.Timeout.Infinite,false);
        if(e.Args.Contains("--updated"))window.Dispatcher.InvokeAsync(()=>TextMessageDialog.Show(window,"K VPN was updated to Windows "+WindowsUpdater.DisplayVersion+". Your profiles and theme were kept. Tap Connect when ready.","Update complete"));
    }
    protected override void OnExit(ExitEventArgs e){showWait?.Unregister(null);showSignal?.Dispose();if(MainWindow is MainWindow window)window.Cleanup();single?.Dispose();base.OnExit(e);}
}
