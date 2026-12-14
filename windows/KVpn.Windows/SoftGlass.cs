using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Effects;
using System.Windows.Media.Imaging;
using System.Windows.Automation.Peers;
namespace KVpn.Windows;

/// <summary>Own artwork only: frosted surfaces never sample text, other apps or the desktop.</summary>
internal static class GlassArtwork {
    static readonly Dictionary<string,BitmapSource> cache=[];
    static readonly BitmapImage globe=new(new Uri("pack://application:,,,/Assets/Backgrounds/vpn-network-globe.png"));
    internal static Color Color(string value)=>(Color)ColorConverter.ConvertFromString(value);
    static LinearGradientBrush Gradient(string[] colors,double[]? stops=null){var b=new LinearGradientBrush{StartPoint=new(0,0),EndPoint=new(1,1)};for(int i=0;i<colors.Length;i++)b.GradientStops.Add(new(Color(colors[i]),stops?[i]??i/(double)(colors.Length-1)));b.Freeze();return b;}
    internal static DrawingGroup Wallpaper(Size size,bool dark){
        var group=new DrawingGroup();using(var dc=group.Open()){
            dc.PushTransform(new ScaleTransform(size.Width/400,size.Height/840));
            dc.DrawRectangle(Gradient(["#087EBC","#3452E8","#8B37DD","#E43E8B"],[0,.4,.73,1]),null,new Rect(0,0,400,840));
            var cyan=new RadialGradientBrush(Color("#D934E0D9"),Color("#0034E0D9")){Center=new(.06,.06),GradientOrigin=new(.06,.06),RadiusX=.85,RadiusY=.8};dc.DrawRectangle(cyan,null,new Rect(0,0,400,840));
            var warm=new RadialGradientBrush{Center=new(1,1),GradientOrigin=new(1,1),RadiusX=.8,RadiusY=.72};warm.GradientStops.Add(new(Color("#F2FFAD54"),0));warm.GradientStops.Add(new(Color("#80FB7185"),.48));warm.GradientStops.Add(new(Color("#00FB7185"),1));dc.DrawRectangle(warm,null,new Rect(0,0,400,840));
            dc.DrawRectangle(new SolidColorBrush(Color(dark?"#B20B1018":"#A8FFFFFF")),null,new Rect(0,0,400,840));
            dc.PushOpacity(dark?.19:.16);var globeBrush=new ImageBrush(globe){Stretch=Stretch.UniformToFill};dc.PushOpacityMask(new RadialGradientBrush(Colors.White,Colors.Transparent){RadiusX=.58,RadiusY=.54});dc.DrawRectangle(globeBrush,null,new Rect(-65,130,530,600));dc.Pop();dc.Pop();dc.Pop();
        }group.Freeze();return group;
    }
    internal static BitmapSource Frost(Size size,bool dark){
        int w=Math.Max(1,(int)Math.Ceiling(size.Width)),h=Math.Max(1,(int)Math.Ceiling(size.Height));string key=$"{dark}:{w}:{h}";if(cache.TryGetValue(key,out var ready))return ready;
        double scale=Math.Min(1,640d/Math.Max(w,h));int bw=Math.Max(1,(int)Math.Ceiling(w*scale)),bh=Math.Max(1,(int)Math.Ceiling(h*scale));
        var scene=new DrawingVisual{Effect=new BlurEffect{Radius=18,RenderingBias=RenderingBias.Performance}};using(var dc=scene.RenderOpen()){dc.DrawDrawing(Wallpaper(new Size(bw,bh),dark));}
        var bitmap=new RenderTargetBitmap(bw,bh,96,96,PixelFormats.Pbgra32);bitmap.Render(scene);bitmap.Freeze();if(cache.Count>=4)cache.Clear();cache[key]=bitmap;return bitmap;
    }
    internal static Brush Sample(FrameworkElement view,bool dark){
        var window=Window.GetWindow(view);var anchor=window?.Content as FrameworkElement;Size size=anchor is {ActualWidth:>0,ActualHeight:>0}?new(anchor.ActualWidth,anchor.ActualHeight):new(Math.Max(1,view.ActualWidth),Math.Max(1,view.ActualHeight));Point offset=new();
        if(anchor!=null)try{offset=view.TranslatePoint(new Point(),anchor);}catch(InvalidOperationException){}
        var image=Frost(size,dark);double sx=image.PixelWidth/size.Width,sy=image.PixelHeight/size.Height;
        return new ImageBrush(image){ViewboxUnits=BrushMappingMode.Absolute,Viewbox=new Rect(offset.X*sx,offset.Y*sy,Math.Max(1,view.ActualWidth)*sx,Math.Max(1,view.ActualHeight)*sy),Stretch=Stretch.Fill};
    }
    internal static void Material(DrawingContext dc,Rect rect,double radius,Brush frost,bool dark,bool accent=false,double glow=0,Point? hotspot=null){
        dc.DrawRoundedRectangle(frost,null,rect,radius,radius);
        dc.DrawRoundedRectangle(Gradient(accent?(dark?["#A34C91CE","#92204474"]:["#C9F0FAFF","#A394C9F6"]):(dark?["#8A5D6D80","#8A263B50"]:["#A8FFFFFF","#8AD8EAF7"])),null,rect,radius,radius);
        dc.DrawRoundedRectangle(null,new Pen(Gradient(dark?["#C2D7F0FF","#24486A87","#8AA3CAE9"]:["#FFFFFFFF","#404C83AA","#D9EDFAFF"],[0,.6,1]),1.1),rect,radius,radius);
        var inset=rect;inset.Inflate(-1.2,-1.2);if(inset.Width>0&&inset.Height>0)dc.DrawRoundedRectangle(null,new Pen(Gradient(["#88FFFFFF","#00FFFFFF","#50FFFFFF"],[0,.5,1]),.8),inset,Math.Max(0,radius-1),Math.Max(0,radius-1));
        if(glow>0){Point point=hotspot??new Point(.25,.1);var light=new RadialGradientBrush(System.Windows.Media.Color.FromArgb((byte)(Math.Clamp(glow,0,1)*110),255,255,255),Colors.Transparent){Center=point,GradientOrigin=point,RadiusX=.8,RadiusY=1.8};dc.DrawRoundedRectangle(light,null,rect,radius,radius);}
    }
}

public sealed class GlassBackdrop:FrameworkElement {
    public static readonly DependencyProperty DarkProperty=DependencyProperty.Register(nameof(Dark),typeof(bool),typeof(GlassBackdrop),new FrameworkPropertyMetadata(false,FrameworkPropertyMetadataOptions.AffectsRender));
    public bool Dark{get=>(bool)GetValue(DarkProperty);set=>SetValue(DarkProperty,value);}
    Size lastSize;bool lastDark;DrawingGroup? art;
    public GlassBackdrop(){IsHitTestVisible=false;Focusable=false;SetResourceReference(DarkProperty,"IsDark");}
    protected override void OnRender(DrawingContext dc){if(ActualWidth<=0||ActualHeight<=0)return;var size=new Size(ActualWidth,ActualHeight);if(art==null||lastSize!=size||lastDark!=Dark){lastSize=size;lastDark=Dark;art=GlassArtwork.Wallpaper(size,Dark);}dc.DrawDrawing(art);}
    protected override AutomationPeer OnCreateAutomationPeer()=>null!;
}

public sealed class GlassSurface:Border {
    public static readonly DependencyProperty DarkProperty=DependencyProperty.Register(nameof(Dark),typeof(bool),typeof(GlassSurface),new FrameworkPropertyMetadata(false,FrameworkPropertyMetadataOptions.AffectsRender));
    public static readonly DependencyProperty AccentProperty=DependencyProperty.Register(nameof(Accent),typeof(bool),typeof(GlassSurface),new FrameworkPropertyMetadata(false,FrameworkPropertyMetadataOptions.AffectsRender));
    public static readonly DependencyProperty GlowProperty=DependencyProperty.Register(nameof(Glow),typeof(double),typeof(GlassSurface),new FrameworkPropertyMetadata(0d,FrameworkPropertyMetadataOptions.AffectsRender));
    public bool Dark{get=>(bool)GetValue(DarkProperty);set=>SetValue(DarkProperty,value);}
    public bool Accent{get=>(bool)GetValue(AccentProperty);set=>SetValue(AccentProperty,value);}
    public double Glow{get=>(double)GetValue(GlowProperty);set=>SetValue(GlowProperty,value);}
    Point hotspot=new(.25,.1);Size sampledSize;Point sampledOffset;bool sampledDark;Brush? frost;
    public GlassSurface(){CornerRadius=new(24);SetResourceReference(DarkProperty,"IsDark");}
    protected override void OnMouseMove(MouseEventArgs e){base.OnMouseMove(e);var p=e.GetPosition(this);hotspot=new(p.X/Math.Max(1,ActualWidth),p.Y/Math.Max(1,ActualHeight));if(Glow>0)InvalidateVisual();}
    protected override void OnRender(DrawingContext dc){if(ActualWidth<2||ActualHeight<2)return;var anchor=Window.GetWindow(this)?.Content as FrameworkElement;Point offset=new();if(anchor!=null)try{offset=TranslatePoint(new(),anchor);}catch(InvalidOperationException){}var size=anchor?.RenderSize??RenderSize;if(frost==null||sampledSize!=size||sampledOffset!=offset||sampledDark!=Dark){sampledSize=size;sampledOffset=offset;sampledDark=Dark;frost=GlassArtwork.Sample(this,Dark);}GlassArtwork.Material(dc,new Rect(.8,.8,ActualWidth-1.6,ActualHeight-1.6),CornerRadius.TopLeft,frost,Dark,Accent,Glow,hotspot);}
}

internal static class GlassTheme {
    [System.Runtime.InteropServices.DllImport("dwmapi.dll")]static extern int DwmSetWindowAttribute(IntPtr hwnd,int attribute,ref int value,int size);
    internal static void InstallStyles(ResourceDictionary resources){
        var surface=new FrameworkElementFactory(typeof(GlassSurface),"Surface");surface.SetValue(Border.CornerRadiusProperty,new CornerRadius(22));surface.SetBinding(Border.PaddingProperty,new System.Windows.Data.Binding("Padding"){RelativeSource=new(System.Windows.Data.RelativeSourceMode.TemplatedParent)});var content=new FrameworkElementFactory(typeof(ContentPresenter));content.SetValue(FrameworkElement.VerticalAlignmentProperty,VerticalAlignment.Center);content.SetBinding(FrameworkElement.HorizontalAlignmentProperty,new System.Windows.Data.Binding("HorizontalContentAlignment"){RelativeSource=new(System.Windows.Data.RelativeSourceMode.TemplatedParent)});surface.AppendChild(content);
        var template=new ControlTemplate(typeof(Button)){VisualTree=surface};template.Triggers.Add(new Trigger{Property=UIElement.IsMouseOverProperty,Value=true,Setters={new Setter(GlassSurface.GlowProperty,.45,"Surface")}});template.Triggers.Add(new Trigger{Property=Button.IsPressedProperty,Value=true,Setters={new Setter(GlassSurface.GlowProperty,.9,"Surface")}});template.Triggers.Add(new Trigger{Property=UIElement.IsKeyboardFocusedProperty,Value=true,Setters={new Setter(GlassSurface.AccentProperty,true,"Surface")}});template.Triggers.Add(new Trigger{Property=UIElement.IsEnabledProperty,Value=false,Setters={new Setter(UIElement.OpacityProperty,.45)}});
        var buttons=new Style(typeof(Button));buttons.Setters.Add(new Setter(Control.TemplateProperty,template));buttons.Setters.Add(new Setter(Control.ForegroundProperty,new DynamicResourceExtension("Ink")));buttons.Setters.Add(new Setter(Control.PaddingProperty,new Thickness(14,10,14,10)));buttons.Setters.Add(new Setter(Control.CursorProperty,Cursors.Hand));buttons.Setters.Add(new Setter(Control.HorizontalContentAlignmentProperty,HorizontalAlignment.Stretch));resources[typeof(Button)]=buttons;
        var row=new FrameworkElementFactory(typeof(GlassSurface),"Row");row.SetValue(Border.CornerRadiusProperty,new CornerRadius(16));row.SetBinding(Border.PaddingProperty,new System.Windows.Data.Binding("Padding"){RelativeSource=new(System.Windows.Data.RelativeSourceMode.TemplatedParent)});row.AppendChild(new FrameworkElementFactory(typeof(ContentPresenter)));var rt=new ControlTemplate(typeof(ListBoxItem)){VisualTree=row};rt.Triggers.Add(new Trigger{Property=UIElement.IsMouseOverProperty,Value=true,Setters={new Setter(GlassSurface.GlowProperty,.5,"Row")}});rt.Triggers.Add(new Trigger{Property=ListBoxItem.IsSelectedProperty,Value=true,Setters={new Setter(GlassSurface.AccentProperty,true,"Row")}});
        var rows=new Style(typeof(ListBoxItem));rows.Setters.Add(new Setter(Control.TemplateProperty,rt));rows.Setters.Add(new Setter(Control.ForegroundProperty,new DynamicResourceExtension("Ink")));rows.Setters.Add(new Setter(Control.HorizontalContentAlignmentProperty,HorizontalAlignment.Stretch));rows.Setters.Add(new Setter(Control.PaddingProperty,new Thickness(18,8,14,8)));rows.Setters.Add(new Setter(FrameworkElement.MarginProperty,new Thickness(2,3,2,3)));resources[typeof(ListBoxItem)]=rows;
        foreach(var type in new[]{typeof(TextBox),typeof(PasswordBox)}){var input=new Style(type);input.Setters.Add(new Setter(Control.ForegroundProperty,new DynamicResourceExtension("Ink")));input.Setters.Add(new Setter(Control.BackgroundProperty,new DynamicResourceExtension("Card")));input.Setters.Add(new Setter(Control.BorderBrushProperty,new SolidColorBrush(Colors.White){Opacity=.55}));input.Setters.Add(new Setter(Control.PaddingProperty,new Thickness(10,8,10,8)));resources[type]=input;}
        resources[typeof(System.Windows.Controls.Primitives.ScrollBar)]=(Style)System.Windows.Markup.XamlReader.Parse("""
<Style xmlns="http://schemas.microsoft.com/winfx/2006/xaml/presentation" xmlns:x="http://schemas.microsoft.com/winfx/2006/xaml" TargetType="ScrollBar">
 <Setter Property="Width" Value="10"/><Setter Property="Background" Value="Transparent"/>
 <Setter Property="Template"><Setter.Value><ControlTemplate TargetType="ScrollBar"><Grid Background="Transparent"><Track x:Name="PART_Track" Orientation="{TemplateBinding Orientation}" IsDirectionReversed="True" Minimum="{TemplateBinding Minimum}" Maximum="{TemplateBinding Maximum}" Value="{Binding Value, RelativeSource={RelativeSource TemplatedParent}, Mode=TwoWay}" ViewportSize="{TemplateBinding ViewportSize}">
 <Track.DecreaseRepeatButton><RepeatButton Command="{x:Static ScrollBar.PageUpCommand}" Opacity="0" Focusable="False"/></Track.DecreaseRepeatButton>
 <Track.Thumb><Thumb><Thumb.Template><ControlTemplate TargetType="Thumb"><Border Background="{DynamicResource Muted}" Opacity="0.42" CornerRadius="3" Margin="2"/></ControlTemplate></Thumb.Template></Thumb></Track.Thumb>
 <Track.IncreaseRepeatButton><RepeatButton Command="{x:Static ScrollBar.PageDownCommand}" Opacity="0" Focusable="False"/></Track.IncreaseRepeatButton>
 </Track></Grid></ControlTemplate></Setter.Value></Setter>
</Style>
""");
    }
    internal static void Wrap(Window window,UIElement content){var root=new Grid{ClipToBounds=true};root.Children.Add(new GlassBackdrop());root.Children.Add(content);window.Content=root;window.SourceInitialized+=(_,_)=>{var handle=new System.Windows.Interop.WindowInteropHelper(window).Handle;int dark=window.TryFindResource("IsDark") is true?1:0;if(handle!=IntPtr.Zero)DwmSetWindowAttribute(handle,20,ref dark,4);};}
}
