using System.Windows;
namespace KVpn.Windows;
public partial class App:Application {
    private System.Threading.Mutex? single;
    protected override void OnStartup(StartupEventArgs e){
        base.OnStartup(e);
        if(e.Args.Length==2&&e.Args[0]=="--apply-update"){
            try{System.Threading.Tasks.Task.Run(()=>UpdateInstaller.Apply(e.Args[1])).GetAwaiter().GetResult();Shutdown(0);}
            catch(Exception error){try{string cache=WindowsUpdater.CachePath(System.IO.Path.GetDirectoryName(System.IO.Path.GetFullPath(e.Args[1]))!);System.IO.File.WriteAllText(System.IO.Path.Combine(cache,"installer-error.txt"),error.Message);}catch{}Shutdown(1);}return;
        }
        if(e.Args.Contains("--self-test")){try{System.Threading.Tasks.Task.Run(SelfTests.Run).GetAwaiter().GetResult();Shutdown(0);}catch(Exception x){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"self-test-failure.txt"),x.ToString());Shutdown(1);}return;}
        single=new System.Threading.Mutex(true,"Local\\KVpn.Windows",out bool fresh);
        if(!fresh){bool acquired=false;if(e.Args.Contains("--connect")){try{acquired=single.WaitOne(TimeSpan.FromSeconds(5));}catch(System.Threading.AbandonedMutexException){acquired=true;}}if(!acquired){MessageBox.Show("K VPN is already open.","K VPN");Shutdown();return;}}
        var window=new MainWindow(e.Args.Contains("--connect"));MainWindow=window;window.Show();
        if(e.Args.Contains("--updated"))window.Dispatcher.InvokeAsync(()=>MessageBox.Show(window,"K VPN was updated to Windows "+WindowsUpdater.DisplayVersion+". Your profiles and theme were kept. Tap Connect when ready.","Update complete"));
    }
    protected override void OnExit(ExitEventArgs e){single?.Dispose();base.OnExit(e);}
}
