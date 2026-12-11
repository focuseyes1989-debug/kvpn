package kvpnengine
import (
 "errors"
 "testing"
 "github.com/sagernet/sing-box/adapter"
)
type testNetworkManager struct{adapter.NetworkManager;updated bool;failure error}
func(n *testNetworkManager) UpdateInterfaces()error{n.updated=true;return n.failure}
func TestPlatformInitializesInterfaces(t *testing.T){p:=&platform{};n:=&testNetworkManager{};if err:=p.Initialize(n);err!=nil||!n.updated{t.Fatal("network interfaces were not initialized")};want:=errors.New("interface discovery failed");n=&testNetworkManager{failure:want};if err:=p.Initialize(n);!errors.Is(err,want){t.Fatal("interface discovery error was hidden")}}
