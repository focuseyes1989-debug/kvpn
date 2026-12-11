using System.IO;
using System.Text;
namespace KVpn.Windows;
public static class GateTests {
 public static int Run(){int count=0;void Check(bool ok){if(!ok)throw new Exception("Free VPN validation failed.");count++;}
 string config="dev tun\nproto tcp\nremote 8.8.8.8 443\ncipher AES-128-CBC\nauth SHA1\n<ca>test</ca>\n<cert>test</cert>\n<key>test</key>";var server=new GateServer("8.8.8.8","JP",1,config);Check((string)server.Endpoint()["network"]=="tcp");
 foreach(string bad in new[]{config+"\nup unsupported",config+"\nplugin unsupported",config.Replace("8.8.8.8","127.0.0.1"),config.Replace("AES-128-CBC","NULL"),config+"\nremote 8.8.8.8 443"}){bool rejected=false;try{(server with{Config=bad}).Endpoint();}catch(FormatException){rejected=true;}Check(rejected);}
 Check(GateDirectory.Csv("a,\"b,c\",\"d\"\"e\"").SequenceEqual(new[]{"a","b,c","d\"e"}));
 string row="host,8.8.8.8,12,10,1,Japan,JP,0,0,0,0,2 Weeks,operator,message,"+Convert.ToBase64String(Encoding.UTF8.GetBytes(config));Check(GateDirectory.Parse("*vpn_servers\n#header\n"+row+"\n*\n").Count==1);Check(GateDirectory.Parse(row.Replace(",JP,",",XX,")).Count==0);
 Check(!server.Endpoint().ContainsKey("username")&&!server.Endpoint().ContainsKey("password"));Check(server.EngineConfig(38274,false).Contains("\"auto_detect_interface\":false"));
 string json=server.EngineConfig(38274,true);Check(json.Contains("free-vpn")&&!json.Contains("private_key"));Check(json.Contains("block_ipv6")&&json.Contains("ipv4_only"));string? live=Environment.GetEnvironmentVariable("KVPN_TEST_GATE_DIRECTORY");if(!string.IsNullOrEmpty(live)){var servers=GateDirectory.Parse(File.ReadAllText(live));Check(servers.Count>0);foreach(var candidate in servers.Take(3)){var info=new System.Diagnostics.ProcessStartInfo(Engine.Binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardInput=true,RedirectStandardError=true};info.ArgumentList.Add("check");info.ArgumentList.Add("-c");info.ArgumentList.Add("stdin");using var process=System.Diagnostics.Process.Start(info)!;process.StandardInput.Write(candidate.EngineConfig(38274,true));process.StandardInput.Close();string errors=process.StandardError.ReadToEnd();process.WaitForExit();if(process.ExitCode!=0)throw new Exception("Free VPN engine schema rejected: "+errors);count++;}}return count;
 }
}
