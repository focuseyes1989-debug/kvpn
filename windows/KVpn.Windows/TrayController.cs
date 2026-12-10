using System.Windows;
using Drawing=System.Drawing;
using Forms=System.Windows.Forms;
namespace KVpn.Windows;

public sealed class TrayController:IDisposable {
    private readonly Forms.NotifyIcon icon;
    private readonly Forms.ContextMenuStrip menu;
    private readonly Drawing.Icon drawingIcon;
    private readonly Forms.ToolStripMenuItem statusItem,connectionItem,updatesItem,exitItem;
    private readonly MainWindow window;
    private VpnController.State? previous;
    private bool disposed;
    public TrayController(MainWindow window,Action toggle,Action checkUpdates,Action exit){
        this.window=window;
        using(var resource=Application.GetResourceStream(new Uri("pack://application:,,,/Assets/K.ico"))!.Stream)
        using(var source=new Drawing.Icon(resource))drawingIcon=(Drawing.Icon)source.Clone();
        menu=new Forms.ContextMenuStrip{Renderer=new Forms.ToolStripSystemRenderer()};
        menu.Items.Add("Open K VPN",null,(_,_)=>window.ShowFromTray());
        statusItem=new Forms.ToolStripMenuItem("Not connected"){Enabled=false};menu.Items.Add(statusItem);menu.Items.Add(new Forms.ToolStripSeparator());
        connectionItem=new Forms.ToolStripMenuItem("Connect",null,(_,_)=>{if(window.IsEnabled)toggle();});menu.Items.Add(connectionItem);
        updatesItem=new Forms.ToolStripMenuItem("Check for updates",null,(_,_)=>{if(window.IsEnabled){window.ShowFromTray();checkUpdates();}});menu.Items.Add(updatesItem);
        menu.Items.Add(new Forms.ToolStripSeparator());exitItem=new Forms.ToolStripMenuItem("Exit",null,(_,_)=>{if(window.IsEnabled)exit();});menu.Items.Add(exitItem);
        icon=new Forms.NotifyIcon{Icon=drawingIcon,Text="K VPN — Not connected",ContextMenuStrip=menu,Visible=true};
        icon.DoubleClick+=(_,_)=>window.ShowFromTray();menu.Opening+=(_,_)=>Update(previous??VpnController.State.Idle,window.IsEnabled);
    }
    public void Update(VpnController.State state,bool enabled){
        if(disposed)return;
        if(previous!=state){previous=state;string label=state switch{VpnController.State.Connected=>"Connected",VpnController.State.Connecting=>"Connecting…",VpnController.State.Error=>"Connection failed",_=>"Not connected"};statusItem.Text=label;icon.Text="K VPN — "+label;connectionItem.Text=state==VpnController.State.Connected?"Disconnect":state==VpnController.State.Connecting?"Cancel connection":"Connect";}
        connectionItem.Enabled=updatesItem.Enabled=exitItem.Enabled=enabled;
    }
    public void ShowBackgroundNotice(){if(!disposed){icon.BalloonTipTitle="K VPN is running in the background";icon.BalloonTipText="Double-click the tray icon to reopen. Choose Exit to disconnect and quit.";icon.ShowBalloonTip(4000);}}
    public void Dispose(){if(disposed)return;disposed=true;icon.Visible=false;icon.Dispose();menu.Dispose();drawingIcon.Dispose();}
}
