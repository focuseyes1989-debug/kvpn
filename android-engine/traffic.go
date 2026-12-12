package kvpnengine

import (
 "context"
 "net"
 "sync/atomic"
 "github.com/sagernet/sing-box/adapter"
 tun "github.com/sagernet/sing-tun"
 "github.com/sagernet/sing/common/bufio"
 N "github.com/sagernet/sing/common/network"
)

// Aggregate routed application bytes only: no destination/connection history is retained.
type trafficCounter struct { upload atomic.Int64; download atomic.Int64 }
var _ adapter.ConnectionTracker = (*trafficCounter)(nil)
func (c *trafficCounter) RoutedConnection(_ context.Context, conn net.Conn, _ adapter.InboundContext, _ adapter.Rule, _ adapter.Outbound) net.Conn {
 return bufio.NewInt64CounterConn(conn,[]*atomic.Int64{&c.upload},[]*atomic.Int64{&c.download})
}
func (c *trafficCounter) RoutedPacketConnection(_ context.Context, conn N.PacketConn, _ adapter.InboundContext, _ adapter.Rule, _ adapter.Outbound) N.PacketConn {
 return bufio.NewInt64CounterPacketConn(conn,[]*atomic.Int64{&c.upload},nil,[]*atomic.Int64{&c.download},nil)
}
func (c *trafficCounter) RoutedFlow(_ context.Context, _ adapter.InboundContext, _ adapter.Rule, _ adapter.Outbound) tun.FlowTracker { return c }
func (c *trafficCounter) AttachFlow(tun.FlowHandle) {}
func (c *trafficCounter) CountForward(n int) { if n>0 { c.upload.Add(int64(n)) } }
func (c *trafficCounter) CountReverse(n int) { if n>0 { c.download.Add(int64(n)) } }
func (c *trafficCounter) FlowEstablished() {}
func (c *trafficCounter) CloseFlow(tun.FlowCloseReason) {}
// Downloaded and Uploaded are read atomically across the native service/UI polling threads.
func(e *Engine) Downloaded() int64 { if e.traffic==nil{return 0};return e.traffic.download.Load() }
func(e *Engine) Uploaded() int64 { if e.traffic==nil{return 0};return e.traffic.upload.Load() }
