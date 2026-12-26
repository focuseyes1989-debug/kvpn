using System.IO;
namespace KVpn.Windows;

internal sealed class VpnAccessDeniedException(string message):IOException(message);
internal static class AutoFallbackPolicy {
    internal static async Task Connect(Func<CancellationToken,Task<bool>> warp,Action stopWarp,Func<CancellationToken,Task<bool>> reality,CancellationToken token,TimeSpan? budget=null){
        token.ThrowIfCancellationRequested();bool verified=false;
        using(var deadline=CancellationTokenSource.CreateLinkedTokenSource(token)){
            deadline.CancelAfter(budget??TimeSpan.FromSeconds(45));
            try{verified=await warp(deadline.Token)&&!deadline.IsCancellationRequested;}
            catch(OperationCanceledException)when(!token.IsCancellationRequested){}
            catch(IOException error)when(error is not VpnAccessDeniedException){}
        }
        token.ThrowIfCancellationRequested();
        if(verified)return;
        stopWarp();token.ThrowIfCancellationRequested();
        if(!await reality(token))throw new IOException("Neither WARP nor REALITY could be verified. Your profiles were kept.");
        token.ThrowIfCancellationRequested();
    }
}
