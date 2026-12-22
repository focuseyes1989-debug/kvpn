using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Text.Json.Nodes;
namespace KVpn.Windows;

internal static class ManagedLightway {
    internal const string Slot="lightway-managed";
    internal static JsonObject? Read(){try{return DeviceVip.Load(Slot);}catch{return null;}}
    internal static Task<JsonObject> Refresh(CancellationToken token)=>DeviceVip.Refresh(token,Slot);
    internal static Task Activate(string key,CancellationToken token)=>DeviceVip.Activate(key,token,Slot,"lightway");
    internal static LightwayProfile NativeProfile(JsonObject account,int port){
        if(account["license"]?["protocol"]?.GetValue<string>()!="lightway"||account["license"]?["status"]?.GetValue<string>()!="active")throw new IOException("Lightway device access is not active.");
        var settings=account["lightway"]??throw new IOException("Managed Lightway is unavailable on the server.");
        return new LightwayProfile(1,"127.0.0.1",port,"tcp",settings["server_name"]!.GetValue<string>(),settings["ca_pem"]!.GetValue<string>(),settings["user"]!.GetValue<string>(),settings["password"]!.GetValue<string>(),account["license"]!["expires"]!.GetValue<long>());
    }
}

/// <summary>Fixed Lightway backend, authenticated with the installation's
/// non-exportable CNG identity. No raw public Lightway password endpoint.</summary>
internal sealed class ManagedLightwayBridge:IDisposable {
    readonly TcpListener listener=new(IPAddress.Loopback,0);readonly CancellationTokenSource stop=new();
    readonly System.Collections.Concurrent.ConcurrentDictionary<TcpClient,byte> clients=new();readonly JsonObject account;
    internal int Port=>((IPEndPoint)listener.LocalEndpoint).Port;
    internal ManagedLightwayBridge(JsonObject configuration){account=configuration;listener.Start(8);_=Accept();}
    async Task Accept(){try{while(!stop.IsCancellationRequested){var client=await listener.AcceptTcpClientAsync(stop.Token);if(clients.Count>=4){client.Dispose();continue;}client.NoDelay=true;clients[client]=0;_=Relay(client);}}catch(OperationCanceledException){}catch(SocketException)when(stop.IsCancellationRequested){}}
    async Task Relay(TcpClient client){try{using(client){using var connection=CancellationTokenSource.CreateLinkedTokenSource(stop.Token);connection.CancelAfter(TimeSpan.FromSeconds(15));using var remote=await DeviceVip.Socket(account,account["data_port"]!.GetValue<int>(),connection.Token);using var pump=CancellationTokenSource.CreateLinkedTokenSource(stop.Token);var local=client.GetStream();var up=local.CopyToAsync(remote,pump.Token);var down=remote.CopyToAsync(local,pump.Token);await Task.WhenAny(up,down);pump.Cancel();try{await Task.WhenAll(up,down);}catch(OperationCanceledException){}}}catch(Exception e)when(e is IOException or SocketException or OperationCanceledException or System.Security.Authentication.AuthenticationException){}finally{clients.TryRemove(client,out _);client.Dispose();}}
    public void Dispose(){if(stop.IsCancellationRequested)return;stop.Cancel();listener.Stop();foreach(var client in clients.Keys)client.Dispose();}
}
