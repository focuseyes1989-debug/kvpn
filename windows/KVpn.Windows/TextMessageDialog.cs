using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
namespace KVpn.Windows;

/// <summary>Shared text actions; the hit area remains keyboard accessible without a filled button.</summary>
internal static class DialogTextAction {
 internal static Style Style(){
  var text=new FrameworkElementFactory(typeof(ContentPresenter));text.SetValue(FrameworkElement.HorizontalAlignmentProperty,HorizontalAlignment.Center);text.SetValue(FrameworkElement.VerticalAlignmentProperty,VerticalAlignment.Center);text.SetValue(ContentPresenter.RecognizesAccessKeyProperty,true);
  var area=new FrameworkElementFactory(typeof(Border));area.SetValue(Border.BackgroundProperty,Brushes.Transparent);area.SetBinding(Border.PaddingProperty,new System.Windows.Data.Binding("Padding"){RelativeSource=new(System.Windows.Data.RelativeSourceMode.TemplatedParent)});area.AppendChild(text);
  var style=new Style(typeof(Button));style.Setters.Add(new Setter(Control.TemplateProperty,new ControlTemplate(typeof(Button)){VisualTree=area}));style.Setters.Add(new Setter(Control.ForegroundProperty,new DynamicResourceExtension("Ink")));style.Setters.Add(new Setter(Control.PaddingProperty,new Thickness(14,8,14,8)));style.Setters.Add(new Setter(FrameworkElement.MinHeightProperty,44d));style.Setters.Add(new Setter(FrameworkElement.MinWidthProperty,64d));style.Setters.Add(new Setter(Control.FontSizeProperty,13d));style.Setters.Add(new Setter(Control.CursorProperty,Cursors.Hand));
  style.Triggers.Add(new Trigger{Property=UIElement.IsMouseOverProperty,Value=true,Setters={new Setter(UIElement.OpacityProperty,.75)}});style.Triggers.Add(new Trigger{Property=Button.IsPressedProperty,Value=true,Setters={new Setter(UIElement.OpacityProperty,.5)}});style.Triggers.Add(new Trigger{Property=UIElement.IsKeyboardFocusedProperty,Value=true,Setters={new Setter(Control.FontWeightProperty,FontWeights.Bold),new Setter(Control.ForegroundProperty,new SolidColorBrush(Color.FromRgb(70,145,230)))}});style.Triggers.Add(new Trigger{Property=UIElement.IsEnabledProperty,Value=false,Setters={new Setter(UIElement.OpacityProperty,.4)}});return style;
 }
 internal static void Apply(Button button){button.Style=Style();button.HorizontalAlignment=HorizontalAlignment.Right;}
}

internal sealed class TextMessageWindow:Window {
 internal MessageBoxResult Result {get;private set;}
 internal Button Accept {get;}internal Button? CancelAction {get;}
 internal TextMessageWindow(Window? owner,string message,string title,MessageBoxButton buttons,string positive="OK"){
  if(owner!=null){Owner=owner;Resources.MergedDictionaries.Add(owner.Resources);}else{Resources["Ink"]=Brushes.Black;Resources["Muted"]=new SolidColorBrush(Color.FromRgb(52,72,92));}
  Title=title;Width=380;MaxWidth=Math.Max(260,SystemParameters.WorkArea.Width-32);SizeToContent=SizeToContent.Height;MaxHeight=Math.Max(220,SystemParameters.WorkArea.Height-40);ResizeMode=ResizeMode.NoResize;ShowInTaskbar=false;WindowStartupLocation=owner==null?WindowStartupLocation.CenterScreen:WindowStartupLocation.CenterOwner;
  Background=owner?.Background??Brushes.White;Foreground=TryFindResource("Ink") as Brush??Brushes.Black;Result=buttons==MessageBoxButton.OKCancel?MessageBoxResult.Cancel:MessageBoxResult.OK;
  var root=new DockPanel{Margin=new Thickness(20)};var heading=new TextBlock{Text=title,FontSize=18,FontWeight=FontWeights.SemiBold,TextWrapping=TextWrapping.Wrap,Margin=new Thickness(0,0,0,14)};DockPanel.SetDock(heading,Dock.Top);root.Children.Add(heading);
  var actions=new WrapPanel{HorizontalAlignment=HorizontalAlignment.Right,Margin=new Thickness(0,14,0,0)};DockPanel.SetDock(actions,Dock.Bottom);root.Children.Add(actions);
  if(buttons==MessageBoxButton.OKCancel){CancelAction=new Button{Content="Cancel",IsCancel=true};DialogTextAction.Apply(CancelAction);CancelAction.Click+=(_,_)=>{Result=MessageBoxResult.Cancel;Close();};actions.Children.Add(CancelAction);}
  Accept=new Button{Content=positive,IsDefault=true,IsCancel=buttons==MessageBoxButton.OK};DialogTextAction.Apply(Accept);Accept.Click+=(_,_)=>{Result=MessageBoxResult.OK;Close();};actions.Children.Add(Accept);
  root.Children.Add(new ScrollViewer{VerticalScrollBarVisibility=ScrollBarVisibility.Auto,HorizontalScrollBarVisibility=ScrollBarVisibility.Disabled,MaxHeight=Math.Max(80,SystemParameters.WorkArea.Height-220),Content=new TextBlock{Text=message,FontSize=13,LineHeight=20,TextWrapping=TextWrapping.Wrap,Foreground=TryFindResource("Muted") as Brush??Foreground}});GlassTheme.Wrap(this,root);Loaded+=(_,_)=>{if(CancelAction!=null)CancelAction.Focus();else Accept.Focus();};
 }
}
internal static class TextMessageDialog {
 internal static MessageBoxResult Show(Window owner,string message,string title,MessageBoxButton buttons=MessageBoxButton.OK){var dialog=new TextMessageWindow(owner,message,title,buttons,buttons==MessageBoxButton.OKCancel?"Agree & connect":"OK");dialog.ShowDialog();return dialog.Result;}
 internal static MessageBoxResult Show(string message,string title)=>ShowUnowned(message,title);
 static MessageBoxResult ShowUnowned(string message,string title){var dialog=new TextMessageWindow(null,message,title,MessageBoxButton.OK);dialog.ShowDialog();return dialog.Result;}
}
