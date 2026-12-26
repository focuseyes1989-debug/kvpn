namespace KVpn.Windows;

internal static class WarpRoutePolicy {
    internal static readonly TimeSpan FastProbe=TimeSpan.FromSeconds(6),PatientProbe=TimeSpan.FromSeconds(12);
    internal static readonly TimeSpan FastSearch=TimeSpan.FromSeconds(60),Search=TimeSpan.FromSeconds(84);
    internal static IReadOnlyList<string> Candidates(string saved){
        Profile.SplitEndpoint(saved);
        var routes=new List<string>();var seen=new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        void Add(string endpoint){if(seen.Add(endpoint))routes.Add(endpoint);}
        Add(saved);
        Add(saved[..(saved.LastIndexOf(':')+1)]+"500");
        Add("188.114.99.1:500");
        Add("188.114.98.205:4500");Add("162.159.195.88:2408");Add("188.114.98.1:1701");
        foreach(string host in new[]{"188.114.98.1","188.114.96.1","162.159.192.1","162.159.193.1","162.159.195.1","188.114.97.1"})Add(host+":500");
        Add("188.114.98.29:2408");
        foreach(int port in new[]{4500,2408,1701})foreach(string host in new[]{"188.114.98.1","188.114.99.1","162.159.192.1"})Add(host+":"+port);
        return routes;
    }
    internal static IReadOnlyList<string> PatientCandidates(string saved)=>new[]{Candidates(saved)[0],"188.114.98.1:500",Profile.SplitEndpoint(saved).Item2==500?"188.114.98.205:4500":saved}.Distinct().ToArray();
    internal static TimeSpan Budget(TimeSpan remaining,TimeSpan maximum)=>remaining<=TimeSpan.Zero?TimeSpan.Zero:remaining<maximum?remaining:maximum;
    // One linked deadline covers startup, proxy trace and system trace together.
    // A local timeout means try another route; user cancellation must propagate.
    internal static async Task<bool> Probe(Func<CancellationToken,Task<bool>> verify,TimeSpan budget,CancellationToken token){
        token.ThrowIfCancellationRequested();if(budget<=TimeSpan.Zero)return false;
        using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(budget);
        try{bool ok=await verify(deadline.Token);token.ThrowIfCancellationRequested();return ok&&!deadline.IsCancellationRequested;}
        catch(OperationCanceledException)when(!token.IsCancellationRequested){return false;}
    }
}
