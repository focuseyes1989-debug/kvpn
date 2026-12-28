using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Threading;
namespace KVpn.Windows;
/** Android-style capsule switch: blue busy thumb stays at the off position. */
public sealed class PowerButton:Button {
    public bool Dark {get;set;}
    public static readonly DependencyProperty PositionProperty=DependencyProperty.Register(nameof(Position),typeof(double),typeof(PowerButton),new FrameworkPropertyMetadata(0d,FrameworkPropertyMetadataOptions.AffectsRender));
    public double Position {get=>(double)GetValue(PositionProperty);set=>SetValue(PositionProperty,value);}
    VpnController.State status;double phase;readonly DispatcherTimer timer=new(){Interval=TimeSpan.FromMilliseconds(30)};
    public VpnController.State Status {get=>status;set{if(status==value)return;status=value;double target=value==VpnController.State.Connected?1:0,current=Position;BeginAnimation(PositionProperty,null);Position=target;if(IsVisible&&SystemParameters.ClientAreaAnimation)BeginAnimation(PositionProperty,new DoubleAnimation(current,target,TimeSpan.FromMilliseconds(200)){EasingFunction=new SineEase{EasingMode=EasingMode.EaseInOut}});Animate();InvalidateVisual();}}
    public PowerButton(){Template=new ControlTemplate(typeof(Button)){VisualTree=new FrameworkElementFactory(typeof(Border))};timer.Tick+=(_,_)=>{phase=(phase+7)%360;InvalidateVisual();};Loaded+=(_,_)=>Animate();Unloaded+=(_,_)=>timer.Stop();IsVisibleChanged+=(_,_)=>Animate();}
    void Animate(){if(IsVisible&&Status==VpnController.State.Connecting&&SystemParameters.ClientAreaAnimation)timer.Start();else timer.Stop();}
    protected override HitTestResult? HitTestCore(PointHitTestParameters p){double r=ActualHeight/2,x=Math.Clamp(p.HitPoint.X,r,Math.Max(r,ActualWidth-r)),dy=p.HitPoint.Y-r;return Math.Pow(p.HitPoint.X-x,2)+dy*dy<=r*r?new PointHitTestResult(this,p.HitPoint):null;}
    protected override void OnRender(DrawingContext dc){
        bool busy=status==VpnController.State.Connecting,up=status==VpnController.State.Connected;double h=Math.Max(1,ActualHeight-4),w=Math.Max(h,ActualWidth-4),r=h/2;
        var color=(Color)ColorConverter.ConvertFromString(busy?(Dark?"#7DB8FF":"#2563EB"):up?(Dark?"#39E58C":"#087A45"):(Dark?"#FFA0A8":"#B54752"));var accent=new SolidColorBrush(color);
        var track=new Rect(2,2,w,h);GlassArtwork.Material(dc,track,r,GlassArtwork.Sample(this,Dark),Dark,false,IsPressed?.7:IsMouseOver?.25:0,new Point(.3,.15));
        dc.DrawRoundedRectangle(new SolidColorBrush(Color.FromArgb(Dark?(byte)35:(byte)12,color.R,color.G,color.B)),null,track,r,r);
        double radius=r-6,cx=2+r+(w-2*r)*Math.Clamp(Position,0,1),cy=2+r;var center=new Point(cx,cy);
        var white=new RadialGradientBrush{GradientOrigin=new Point(.3,.2),Center=new Point(.5,.5),RadiusX=.9,RadiusY=.9};white.GradientStops.Add(new GradientStop(Colors.White,0));white.GradientStops.Add(new GradientStop((Color)ColorConverter.ConvertFromString(Dark?"#B8CEDD":"#D4E5F1"),1));
        dc.DrawEllipse(new SolidColorBrush(Color.FromArgb(30,0,0,0)),null,new Point(cx,cy+3),radius+1,radius+1);dc.DrawEllipse(white,new Pen(new SolidColorBrush(Color.FromArgb(210,255,255,255)),1.2),center,radius,radius);
        var pen=new Pen(accent,3.5){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round,LineJoin=PenLineJoin.Round};
        if(up){var check=new StreamGeometry();using(var c=check.Open()){c.BeginFigure(new Point(cx-radius*.36,cy),false,false);c.LineTo(new Point(cx-radius*.08,cy+radius*.25),true,false);c.LineTo(new Point(cx+radius*.4,cy-radius*.3),true,false);}dc.DrawGeometry(null,pen,check);}
        else {var power=new StreamGeometry();using(var c=power.Open()){c.BeginFigure(new Point(cx-radius*.24,cy-radius*.22),false,false);c.ArcTo(new Point(cx+radius*.24,cy-radius*.22),new Size(radius*.45,radius*.45),0,true,SweepDirection.Counterclockwise,true,false);}dc.DrawGeometry(null,pen,power);dc.DrawLine(pen,new Point(cx,cy-radius*.48),new Point(cx,cy-radius*.04));}
        if(busy){dc.PushTransform(new RotateTransform(phase,cx,cy));var arc=new StreamGeometry();using(var c=arc.Open()){c.BeginFigure(new Point(cx,cy-radius-1),false,false);c.ArcTo(new Point(cx-radius-1,cy),new Size(radius+1,radius+1),0,true,SweepDirection.Clockwise,true,false);}dc.DrawGeometry(null,new Pen(accent,2.8){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round},arc);dc.Pop();}
    }
}
