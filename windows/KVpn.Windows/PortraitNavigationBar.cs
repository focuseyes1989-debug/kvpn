using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Animation;
namespace KVpn.Windows;

public sealed class PortraitNavigationBar:Grid {
    readonly Border pill=new(){CornerRadius=new CornerRadius(16),RenderTransform=new TranslateTransform()};
    readonly Grid tabs=new(){Margin=new Thickness(4)};
    readonly HeaderIcon[] icons=new HeaderIcon[4];readonly TextBlock[] labels=new TextBlock[4];readonly Button[] buttons=new Button[4];
    public event Action<int>? SelectionRequested;
    public int Selected {get;private set;}
    bool dark;
    public bool Dark {get=>dark;set{dark=value;UpdateColors();}}
    public PortraitNavigationBar(){
        Height=60;var surface=new GlassSurface{CornerRadius=new CornerRadius(25),Padding=new Thickness(0)};Children.Add(surface);
        var layer=new Canvas{Margin=new Thickness(4),IsHitTestVisible=false};layer.Children.Add(pill);Children.Add(layer);Children.Add(tabs);
        string[] names={"Home","Networks","VIP","Settings"},kinds={"home","network","vip","settings"};
        for(int i=0;i<4;i++){
            int index=i;tabs.ColumnDefinitions.Add(new ColumnDefinition());var content=new StackPanel{HorizontalAlignment=HorizontalAlignment.Center,VerticalAlignment=VerticalAlignment.Center};
            icons[i]=new HeaderIcon{Kind=kinds[i],Width=22,Height=22,HorizontalAlignment=HorizontalAlignment.Center};labels[i]=new TextBlock{Text=names[i],FontSize=10.5,TextAlignment=TextAlignment.Center,Margin=new Thickness(0,3,0,0)};content.Children.Add(icons[i]);content.Children.Add(labels[i]);
            var template=new ControlTemplate(typeof(Button));var border=new FrameworkElementFactory(typeof(Border));border.SetValue(Border.BackgroundProperty,Brushes.Transparent);border.SetValue(Border.CornerRadiusProperty,new CornerRadius(16));var presenter=new FrameworkElementFactory(typeof(ContentPresenter));presenter.SetValue(HorizontalAlignmentProperty,HorizontalAlignment.Center);presenter.SetValue(VerticalAlignmentProperty,VerticalAlignment.Center);border.AppendChild(presenter);template.VisualTree=border;
            var b=new Button{Content=content,Template=template,Padding=new Thickness(0),Cursor=System.Windows.Input.Cursors.Hand};System.Windows.Automation.AutomationProperties.SetName(b,names[i]);b.Click+=(_,_)=>SelectionRequested?.Invoke(index);buttons[i]=b;Grid.SetColumn(b,i);tabs.Children.Add(b);
        }
        SizeChanged+=(_,_)=>Select(Selected,false);UpdateColors();
    }
    void UpdateColors(){
        pill.Background=new SolidColorBrush((Color)ColorConverter.ConvertFromString(dark?"#334F8FC9":"#225A91CC"));
        for(int i=0;i<4;i++){if(icons[i]==null)continue;var brush=new SolidColorBrush((Color)ColorConverter.ConvertFromString(i==Selected?(dark?"#7DB8FF":"#245C93"):(dark?"#C3D2E0":"#34485C")));icons[i].Foreground=brush;labels[i].Foreground=brush;System.Windows.Automation.AutomationProperties.SetHelpText(buttons[i],i==Selected?"Selected":"Open page");}
    }
    public void Select(int index,bool animate=true){
        Selected=Math.Clamp(index,0,3);double width=Math.Max(0,ActualWidth-8)/4;double target=width*Selected;var transform=(TranslateTransform)pill.RenderTransform;
        pill.Width=width;pill.Height=Math.Max(0,ActualHeight-8);double current=transform.X;transform.BeginAnimation(TranslateTransform.XProperty,null);transform.X=target;
        if(animate&&IsVisible&&SystemParameters.ClientAreaAnimation)transform.BeginAnimation(TranslateTransform.XProperty,new DoubleAnimation(current,target,TimeSpan.FromMilliseconds(220)){EasingFunction=new SineEase{EasingMode=EasingMode.EaseInOut}});
        UpdateColors();
    }
}
