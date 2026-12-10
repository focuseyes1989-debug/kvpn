using System.Windows;
namespace KVpn.Windows;
public partial class App:Application {
    private System.Threading.Mutex? single;
    protected override void OnStartup(StartupEventArgs e){
        base.OnStartup(e);
        if(e.Args.Contains("--self-test")){try{System.Threading.Tasks.Task.Run(SelfTests.Run).GetAwaiter().GetResult();Shutdown(0);}catch(Exception x){System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"self-test-failure.txt"),x.ToString());Shutdown(1);}return;}
        single=new System.Threading.Mutex(true,"Local\\KVpn.Windows",out bool fresh);
        if(!fresh){bool acquired=false;if(e.Args.Contains("--connect")){try{acquired=single.WaitOne(TimeSpan.FromSeconds(5));}catch(System.Threading.AbandonedMutexException){acquired=true;}}if(!acquired){MessageBox.Show("K VPN is already open.","K VPN");Shutdown();return;}}
        var window=new MainWindow(e.Args.Contains("--connect"));MainWindow=window;window.Show();
    }
    protected override void OnExit(ExitEventArgs e){single?.Dispose();base.OnExit(e);}
}
