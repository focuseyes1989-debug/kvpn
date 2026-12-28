using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
namespace KVpn.Windows;

/// <summary>Resolution-independent outline icons; no font or emoji dependency.</summary>
public sealed class HeaderIcon:Control {
    public static readonly DependencyProperty KindProperty=DependencyProperty.Register(nameof(Kind),typeof(string),typeof(HeaderIcon),new FrameworkPropertyMetadata("moon",FrameworkPropertyMetadataOptions.AffectsRender));
    public string Kind {get=>(string)GetValue(KindProperty);set=>SetValue(KindProperty,value);}
    private static readonly Geometry Moon=Geometry.Parse("M20.9,13.1 A9,9 0 0 1 10.9,3.1 A9,9 0 1 0 20.9,13.1 Z");
    private static readonly Geometry Vip=Geometry.Parse("M3,6 L8,10 12,3 16,10 21,6 19,18 5,18 Z M6,21 L18,21");
    private static readonly Geometry Lock=Geometry.Parse("M7,10 L7,7 A5,5 0 0 1 17,7 L17,10 M5,10 L19,10 19,21 5,21 Z M12,14 L12,17");
    private static readonly Geometry Plane=Geometry.Parse("M3,12 L21,3 16,21 12,14 3,12 Z M12,14 L21,3");
    private static readonly Geometry Back=Geometry.Parse("M15,5 L8,12 15,19");
    private static readonly Geometry Download=Geometry.Parse("M12,3 L12,16 M7,11 L12,16 17,11 M4,17 L4,21 20,21 20,17");
    private static readonly Geometry Upload=Geometry.Parse("M12,16 L12,3 M7,8 L12,3 17,8 M4,17 L4,21 20,21 20,17");
    private static readonly Geometry Error=Geometry.Parse("M12,2 A10,10 0 1 0 12,22 A10,10 0 1 0 12,2 M12,7 L12,13 M12,17 L12,17.1");
    private static readonly Geometry Sun=Geometry.Parse("M12,8 A4,4 0 1 0 12,16 A4,4 0 1 0 12,8 M12,2 L12,4 M12,20 L12,22 M2,12 L4,12 M20,12 L22,12 M4.9,4.9 L6.3,6.3 M17.7,17.7 L19.1,19.1 M4.9,19.1 L6.3,17.7 M17.7,6.3 L19.1,4.9");
    private static readonly Geometry Settings=Geometry.Parse("M12,8 A4,4 0 1 0 12,16 A4,4 0 1 0 12,8 M9,3 L15,3 15.5,5.3 17.5,6.5 19.7,5.8 22,10 20.3,11.5 20.3,12.5 22,14 19.7,18.2 17.5,17.5 15.5,18.7 15,21 9,21 8.5,18.7 6.5,17.5 4.3,18.2 2,14 3.7,12.5 3.7,11.5 2,10 4.3,5.8 6.5,6.5 8.5,5.3 Z");
    private static readonly Geometry Home=Geometry.Parse("M3,11 L12,3 21,11 M5,10 L5,21 10,21 10,15 14,15 14,21 19,21 19,10");
    private static readonly Geometry Network=Geometry.Parse("M12,2 A10,10 0 1 0 12,22 A10,10 0 1 0 12,2 M2,12 L22,12 M12,2 C6,7 6,17 12,22 C18,17 18,7 12,2 M5,6 L19,6 M5,18 L19,18");
    private static readonly Geometry Speed=Geometry.Parse("M4,19 A10,10 0 1 1 20,19 M5,15 L7,14 M6,7 L8,9 M12,3 L12,6 M19,7 L17,9 M19,15 L21,15 M12,15 L17,8 M10,15 A2,2 0 1 0 14,15 A2,2 0 1 0 10,15");
    private static readonly Geometry Bell=Geometry.Parse("M6,17 L6,9 A6,6 0 0 1 18,9 L18,17 21,19 3,19 Z M10,22 L14,22 M12,1 L12,3");
    public HeaderIcon(){IsHitTestVisible=false;Focusable=false;}
    protected override void OnRender(DrawingContext dc){
        base.OnRender(dc);double scale=Math.Min(ActualWidth,ActualHeight)/24;
        dc.PushTransform(new TranslateTransform((ActualWidth-24*scale)/2,(ActualHeight-24*scale)/2));dc.PushTransform(new ScaleTransform(scale,scale));
        var pen=new Pen(Foreground,1.7){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round,LineJoin=PenLineJoin.Round};
        dc.DrawGeometry(null,pen,Kind=="route"?Geometry.Parse("M4,20 L20,4 M7,4 L20,4 20,17"):Kind=="refresh"?Geometry.Parse("M20,8 A9,9 0 1 0 21,14 M20,3 L20,9 14,9"):Kind=="pause"?Geometry.Parse("M8,5 L8,19 M16,5 L16,19"):Kind=="home"?Home:Kind=="network"?Network:Kind=="speed"?Speed:Kind=="bell"?Bell:Kind=="chevron"?Geometry.Parse("M9,5 L16,12 9,19"):Kind=="download"?Download:Kind=="upload"?Upload:Kind=="error"?Error:Kind=="lock"?Lock:Kind=="plane"?Plane:Kind=="vip"?Vip:Kind=="back"?Back:Kind=="settings"?Settings:Kind=="sun"?Sun:Moon);dc.Pop();dc.Pop();
    }
}
