using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Effects;
using System.Windows.Threading;
namespace KVpn.Windows;
public sealed class PowerButton:Button {
    public bool Dark {get;set;}
    private VpnController.State status;
    public VpnController.State Status {get=>status;set{if(status==value)return;status=value;AnimateIfNeeded();InvalidateVisual();}}
    private double phase;
    private readonly DispatcherTimer timer=new(){Interval=TimeSpan.FromMilliseconds(30)};
    private Brush? frost;private Size frostSize;private Point frostOffset,hotspot=new(.25,.1);private bool frostDark;
    public PowerButton(){Template=new ControlTemplate(typeof(Button)){VisualTree=new FrameworkElementFactory(typeof(Border))};Effect=new DropShadowEffect{BlurRadius=15,ShadowDepth=4,Opacity=.14};timer.Tick+=(_,_)=>{phase=(phase+4)%360;InvalidateVisual();};Loaded+=(_,_)=>AnimateIfNeeded();Unloaded+=(_,_)=>timer.Stop();IsVisibleChanged+=(_,_)=>AnimateIfNeeded();}
    private void AnimateIfNeeded(){if(IsVisible&&Status==VpnController.State.Connecting&&SystemParameters.ClientAreaAnimation)timer.Start();else timer.Stop();}
    protected override void OnMouseEnter(System.Windows.Input.MouseEventArgs e){base.OnMouseEnter(e);InvalidateVisual();}
    protected override void OnMouseLeave(System.Windows.Input.MouseEventArgs e){base.OnMouseLeave(e);InvalidateVisual();}
    protected override void OnMouseMove(System.Windows.Input.MouseEventArgs e){base.OnMouseMove(e);var p=e.GetPosition(this);hotspot=new(p.X/Math.Max(1,ActualWidth),p.Y/Math.Max(1,ActualHeight));InvalidateVisual();}
    protected override HitTestResult? HitTestCore(PointHitTestParameters parameters){var p=parameters.HitPoint;double r=Math.Min(ActualWidth,ActualHeight)/2;return Math.Pow(p.X-ActualWidth/2,2)+Math.Pow(p.Y-ActualHeight/2,2)<=r*r?new PointHitTestResult(this,p):null;}
    protected override void OnRender(DrawingContext dc){
        bool busy=Status==VpnController.State.Connecting,up=Status==VpnController.State.Connected;
        Color accent=(Color)ColorConverter.ConvertFromString(busy?(Dark?"#7DB8FF":"#2563EB"):up?(Dark?"#39E58C":"#087A45"):(Dark?"#FFA0A8":"#B54752"));
        double r=Math.Min(ActualWidth,ActualHeight)/2-2;var center=new Point(ActualWidth/2,ActualHeight/2);var brush=new SolidColorBrush(accent);var anchor=Window.GetWindow(this)?.Content as FrameworkElement;Size size=anchor?.RenderSize??RenderSize;Point offset=anchor==null?new Point():TranslatePoint(new Point(),anchor);
        if(frost==null||frostSize!=size||frostOffset!=offset||frostDark!=Dark){frost=GlassArtwork.Sample(this,Dark);frostSize=size;frostOffset=offset;frostDark=Dark;}
        GlassArtwork.Material(dc,new Rect(center.X-r,center.Y-r,r*2,r*2),r,frost,Dark,false,IsPressed?.9:IsMouseOver?.4:0,hotspot);
        if(!Dark){var white=new RadialGradientBrush{GradientOrigin=new Point(.3,.2),Center=new Point(.5,.5),RadiusX=.8,RadiusY=.8};white.GradientStops.Add(new GradientStop(Colors.White,0));white.GradientStops.Add(new GradientStop(GlassArtwork.Color("#F5FFFFFF"),.6));white.GradientStops.Add(new GradientStop(GlassArtwork.Color("#DEEDF6FF"),1));dc.DrawEllipse(white,null,center,r-1,r-1);}
        dc.DrawEllipse(new SolidColorBrush(Color.FromArgb(Dark?(byte)42:(byte)8,accent.R,accent.G,accent.B)),new Pen(brush,busy?2.2:.9),center,r-1,r-1);
        if(busy){dc.PushTransform(new RotateTransform(phase,center.X,center.Y));var arc=new StreamGeometry();using(var c=arc.Open()){c.BeginFigure(new Point(center.X,center.Y-r),false,false);c.ArcTo(new Point(center.X+r,center.Y),new Size(r,r),0,false,SweepDirection.Clockwise,true,false);}dc.DrawGeometry(null,new Pen(Brushes.White,2.7){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round},arc);dc.Pop();}
        var inner=new StreamGeometry();using(var c=inner.Open()){c.BeginFigure(new Point(center.X-r*.8,center.Y-r*.52),false,false);c.ArcTo(new Point(center.X+r*.8,center.Y-r*.52),new Size(r-3,r-3),0,false,SweepDirection.Clockwise,true,false);}dc.DrawGeometry(null,new Pen(new SolidColorBrush(Color.FromArgb(Dark?(byte)70:(byte)210,255,255,255)),1),inner);
        var power=new StreamGeometry();using(var c=power.Open()){c.BeginFigure(new Point(center.X-r*.20,center.Y-r*.24),false,false);c.ArcTo(new Point(center.X+r*.20,center.Y-r*.24),new Size(r*.29,r*.29),0,true,SweepDirection.Counterclockwise,true,false);}var pen=new Pen(brush,r*.075){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round};dc.DrawGeometry(null,pen,power);dc.DrawLine(pen,new Point(center.X,center.Y-r*.43),new Point(center.X,center.Y-r*.04));
        var label=new FormattedText(busy?"PLEASE WAIT":up?"DISCONNECT":"CONNECT",System.Globalization.CultureInfo.CurrentUICulture,FlowDirection.LeftToRight,new Typeface("Segoe UI"),12,brush,VisualTreeHelper.GetDpi(this).PixelsPerDip);dc.DrawText(label,new Point(center.X-label.Width/2,center.Y+r*.5));
    }
}
