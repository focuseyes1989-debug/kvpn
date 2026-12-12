package kvpnengine
import (
 "context"
 "io"
 "net"
 "testing"
 "time"
 "github.com/sagernet/sing-box/adapter"
)
func TestTrafficDirectionAndClosedTotals(t *testing.T){
 c:=&trafficCounter{};left,right:=net.Pipe();defer right.Close();left.SetDeadline(time.Now().Add(2*time.Second));right.SetDeadline(time.Now().Add(2*time.Second));conn:=c.RoutedConnection(context.Background(),left,adapter.InboundContext{},nil,nil)
 sent:=make(chan error,1);go func(){_,e:=right.Write([]byte("upload"));sent<-e}();data:=make([]byte,6);if _,e:=io.ReadFull(conn,data);e!=nil{t.Fatal(e)};if e:=<-sent;e!=nil{t.Fatal(e)}
 received:=make(chan error,1);go func(){data:=make([]byte,8);_,e:=io.ReadFull(right,data);received<-e}();if _,e:=conn.Write([]byte("download"));e!=nil{t.Fatal(e)};if e:=<-received;e!=nil{t.Fatal(e)};conn.Close()
 e:=&Engine{traffic:c};if e.Uploaded()!=6||e.Downloaded()!=8{t.Fatalf("wrong direction/totals: upload=%d download=%d",e.Uploaded(),e.Downloaded())}
}
func TestTrafficFlowAndNewEngineReset(t *testing.T){c:=&trafficCounter{};c.CountForward(100);c.CountReverse(250);c.CountForward(-1);c.CountReverse(0);e:=&Engine{traffic:c};if e.Uploaded()!=100||e.Downloaded()!=250{t.Fatal("flow accounting")};fresh:=&Engine{traffic:&trafficCounter{}};if fresh.Downloaded()!=0||fresh.Uploaded()!=0{t.Fatal("new engine must reset totals")}}
