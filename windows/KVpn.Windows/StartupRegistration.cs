using Microsoft.Win32;
namespace KVpn.Windows;

// Current-user sign-in startup. No service, elevation, or automatic VPN connection.
internal static class StartupRegistration {
    const string RunPath=@"Software\Microsoft\Windows\CurrentVersion\Run";
    const string ValueName="K VPN";
    public static bool Enabled {get {using var key=Registry.CurrentUser.OpenSubKey(RunPath);return key?.GetValue(ValueName) is string value&&!string.IsNullOrWhiteSpace(value);}}
    internal static string Command(string executable)=>"\""+executable+"\"";
    public static void SetEnabled(bool enabled){
        using var key=Registry.CurrentUser.CreateSubKey(RunPath,true);
        if(enabled)key.SetValue(ValueName,Command(Environment.ProcessPath??throw new InvalidOperationException("Executable path unavailable.")),RegistryValueKind.String);
        else key.DeleteValue(ValueName,false);
    }
    public static void Refresh(){if(Enabled)SetEnabled(true);}
}
