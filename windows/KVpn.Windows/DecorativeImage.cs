using System.Windows.Controls;
using System.Windows.Automation.Peers;
namespace KVpn.Windows;
/** Background artwork is excluded from keyboard focus, input and screen readers. */
public sealed class DecorativeImage:Image {
    public DecorativeImage(){IsHitTestVisible=false;Focusable=false;}
    protected override AutomationPeer OnCreateAutomationPeer()=>null!;
}
