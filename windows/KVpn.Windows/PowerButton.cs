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
    // Match Android's 176 x 68 capsule and seven-unit inset in device-independent units.
    private Rect Track {
        get {
            double w=Math.Min(176,Math.Max(0,ActualWidth-4));
            double h=Math.Min(68,Math.Min(w*.4,Math.Max(0,ActualHeight-10)));
            return new Rect((ActualWidth-w)/2,(ActualHeight-h)/2,w,h);
        }
    }
    protected override HitTestResult? HitTestCore(PointHitTestParameters p){
        var track=Track;
        double r=track.Height/2;
        double x=Math.Clamp(p.HitPoint.X,track.Left+r,track.Right-r);
        return (p.HitPoint-new Point(x,ActualHeight/2)).LengthSquared<=r*r?new PointHitTestResult(this,p.HitPoint):null;
    }
    static Pen Stroke(Brush brush,double width)=>new(brush,width){
        StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round,LineJoin=PenLineJoin.Round
    };
    static void DrawArc(DrawingContext dc,Pen pen,Point center,double radius,double start,double sweep){
        Point At(double degrees){
            double angle=degrees*Math.PI/180;
            return new(center.X+radius*Math.Cos(angle),center.Y+radius*Math.Sin(angle));
        }
        var path=new StreamGeometry();
        using(var g=path.Open()){
            g.BeginFigure(At(start),false,false);
            g.ArcTo(At(start+sweep),new Size(radius,radius),0,sweep>180,SweepDirection.Clockwise,true,false);
        }
        dc.DrawGeometry(null,pen,path);
    }
    protected override void OnRender(DrawingContext dc){
        bool busy=status==VpnController.State.Connecting,up=status==VpnController.State.Connected;
        var track=Track;
        double r=track.Height/2,radius=r-7;
        if(radius<=0)return;
        var accent=GlassArtwork.Color(busy?(Dark?"#7DB8FF":"#2563EB"):up?(Dark?"#39E58C":"#087A45"):(Dark?"#FFA0A8":"#B54752"));
        var tint=GlassArtwork.Color(busy?(Dark?"#44386188":"#446CAFF0"):up?(Dark?"#442E745A":"#4483D7AE"):(Dark?"#4463424F":"#44EFABB6"));
        GlassArtwork.Material(dc,track,r,GlassArtwork.Sample(this,Dark),Dark,false,IsPressed?.7:IsMouseOver?.25:0,new Point(.3,.15));
        dc.DrawRoundedRectangle(new SolidColorBrush(GlassArtwork.Color(Dark?"#55233647":"#253D596D")),null,track,r,r);
        var fill=new LinearGradientBrush(GlassArtwork.Color(Dark?"#18526174":"#28FFFFFF"),GlassArtwork.Color(Dark?"#24223445":"#20E4EDF4"),new Point(0,0),new Point(.65,1));
        fill.GradientStops.Add(new(tint,.52));
        var edge=new LinearGradientBrush(GlassArtwork.Color(Dark?"#B5FFFFFF":"#FFFFFFFF"),GlassArtwork.Color(Dark?"#204D7085":"#80FFFFFF"),90);
        edge.GradientStops.Add(new(Color.FromArgb(101,accent.R,accent.G,accent.B),.55));
        dc.DrawRoundedRectangle(fill,new Pen(edge,1.2),track,r,r);

        double cx=track.Left+r+(track.Width-2*r)*Math.Clamp(Position,0,1),cy=ActualHeight/2;
        var center=new Point(cx,cy);
        var shadow=new RadialGradientBrush(GlassArtwork.Color(Dark?"#55000000":"#28445D72"),Colors.Transparent);
        shadow.GradientStops.Add(new(GlassArtwork.Color(Dark?"#48000000":"#20445D72"),.76));
        dc.DrawEllipse(shadow,null,new Point(cx,cy+3),radius+7,radius+7);
        var thumb=new RadialGradientBrush(Colors.White,GlassArtwork.Color(Dark?"#B89CB4C9":"#D1C5D7E5")){
            Center=new(.375,.3),GradientOrigin=new(.375,.3),RadiusX=.75,RadiusY=.75
        };
        thumb.GradientStops.Add(new(GlassArtwork.Color(Dark?"#E4DFEAF3":"#F0FFFFFF"),.6));
        dc.DrawEllipse(Brushes.White,null,center,radius,radius);
        dc.DrawEllipse(thumb,new Pen(Brushes.White,1),center,radius-.5,radius-.5);

        double s=radius*.38;
        var pen=Stroke(new SolidColorBrush(GlassArtwork.Color(busy?"#2563EB":up?"#087A45":"#8D626B")),3);
        if(busy){
            dc.DrawEllipse(null,Stroke(new SolidColorBrush(GlassArtwork.Color("#D7E4F8")),3),center,s,s);
            DrawArc(dc,pen,center,s,phase,105);
        }else if(up){
            var joint=new Point(cx-s*.15,cy+s*.5);
            dc.DrawLine(pen,new Point(cx-s*.65,cy),joint);
            dc.DrawLine(pen,joint,new Point(cx+s*.75,cy-s*.6));
        }else{
            DrawArc(dc,pen,center,s,-48,276);
            dc.DrawLine(pen,new Point(cx,cy-s*1.15),new Point(cx,cy-s*.15));
        }
    }
}
