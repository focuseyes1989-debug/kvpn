using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Effects;
using System.Windows.Threading;
namespace KVpn.Windows;
public sealed class PowerButton:Button {
    public bool Dark {get;set;}
    public VpnController.State Status {get;set;}
    private double phase;
    public PowerButton(){Template=new ControlTemplate(typeof(Button)){VisualTree=new FrameworkElementFactory(typeof(Border))};Effect=new DropShadowEffect{BlurRadius=18,ShadowDepth=6,Opacity=.22};var timer=new DispatcherTimer{Interval=TimeSpan.FromMilliseconds(30)};timer.Tick+=(_,_)=>{if(IsVisible&&Status==VpnController.State.Connecting){phase=(phase+4)%360;InvalidateVisual();}};Loaded+=(_,_)=>timer.Start();Unloaded+=(_,_)=>timer.Stop();IsVisibleChanged+=(_,_)=>{if(IsVisible)timer.Start();else timer.Stop();};}
    protected override HitTestResult? HitTestCore(PointHitTestParameters parameters){var p=parameters.HitPoint;double r=Math.Min(ActualWidth,ActualHeight)/2;return Math.Pow(p.X-ActualWidth/2,2)+Math.Pow(p.Y-ActualHeight/2,2)<=r*r?new PointHitTestResult(this,p):null;}
    protected override void OnRender(DrawingContext dc){
        bool busy=Status==VpnController.State.Connecting,up=Status==VpnController.State.Connected;
        Color accent=(Color)ColorConverter.ConvertFromString(busy?(Dark?"#7DB8FF":"#2563EB"):up?(Dark?"#39E58C":"#087A45"):(Dark?"#FFA0A8":"#B54752"));
        string top=Dark?(busy?"#254465":up?"#1D5139":"#54313C"):(busy?"#F4F8FF":up?"#F1FFF5":"#FFF5F6");string bottom=Dark?(busy?"#0C1829":up?"#091A14":"#211219"):(busy?"#B6CDF5":up?"#A5CDB7":"#E6B7C1");
        var fill=new LinearGradientBrush((Color)ColorConverter.ConvertFromString(top),(Color)ColorConverter.ConvertFromString(bottom),90);double r=ActualWidth/2-2;var center=new Point(ActualWidth/2,ActualHeight/2);var brush=new SolidColorBrush(accent);
        dc.DrawEllipse(fill,new Pen(brush,busy?3:1.2),center,r,r);
        if(busy){dc.PushTransform(new RotateTransform(phase,center.X,center.Y));var arc=new StreamGeometry();using(var c=arc.Open()){c.BeginFigure(new Point(center.X,center.Y-r),false,false);c.ArcTo(new Point(center.X+r,center.Y),new Size(r,r),0,false,SweepDirection.Clockwise,true,false);}dc.DrawGeometry(null,new Pen(Brushes.White,2.7){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round},arc);dc.Pop();}
        var inner=new StreamGeometry();using(var c=inner.Open()){c.BeginFigure(new Point(center.X-r*.8,center.Y-r*.52),false,false);c.ArcTo(new Point(center.X+r*.8,center.Y-r*.52),new Size(r-3,r-3),0,false,SweepDirection.Clockwise,true,false);}dc.DrawGeometry(null,new Pen(new SolidColorBrush(Color.FromArgb(Dark?(byte)70:(byte)210,255,255,255)),1),inner);
        var power=new StreamGeometry();using(var c=power.Open()){c.BeginFigure(new Point(center.X-r*.20,center.Y-r*.24),false,false);c.ArcTo(new Point(center.X+r*.20,center.Y-r*.24),new Size(r*.29,r*.29),0,true,SweepDirection.Counterclockwise,true,false);}var pen=new Pen(brush,r*.075){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round};dc.DrawGeometry(null,pen,power);dc.DrawLine(pen,new Point(center.X,center.Y-r*.43),new Point(center.X,center.Y-r*.04));
        var label=new FormattedText(busy?"PLEASE WAIT":up?"DISCONNECT":"CONNECT",System.Globalization.CultureInfo.CurrentUICulture,FlowDirection.LeftToRight,new Typeface("Segoe UI"),12,brush,VisualTreeHelper.GetDpi(this).PixelsPerDip);dc.DrawText(label,new Point(center.X-label.Width/2,center.Y+r*.5));
    }
}
