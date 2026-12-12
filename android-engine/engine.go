// Android bridge derived from sing-box v1.14.8 platform adapter (GPL-3.0-or-later).
package kvpnengine
import (
 "context"
 "net/netip"
 "net"
 "os"
 "syscall"
 box "github.com/sagernet/sing-box"
 "github.com/sagernet/sing-box/adapter"
 "github.com/sagernet/sing-box/include"
 "github.com/sagernet/sing-box/option"
 tun "github.com/sagernet/sing-tun"
 "github.com/sagernet/sing/common/control"
 "github.com/sagernet/sing/common/json"
 "github.com/sagernet/sing/common/logger"
 "github.com/sagernet/sing/common/x/list"
 "github.com/sagernet/sing/service"
)
type Protector interface { Protect(fd int32) bool }
type platform struct { fd int; protector Protector; interfaces []adapter.NetworkInterface; defaultInterface *control.Interface }
type interfaceData struct {Name string;Index int;MTU int;Addresses []string}
type Engine struct { instance *box.Box; traffic *trafficCounter }
func Start(config string, fd int32, protector Protector, interfaceJSON string, defaultName string) (*Engine,error) {
 ctx:=box.Context(context.Background(),include.InboundRegistry(),include.OutboundRegistry(),include.EndpointRegistry(),include.DNSTransportRegistry(),include.ServiceRegistry(),include.CertificateProviderRegistry())
 p:=&platform{fd:int(fd),protector:protector};var data []interfaceData
 if err:=json.Unmarshal([]byte(interfaceJSON),&data);err!=nil{return nil,err}
 for _,d:=range data{var addresses []netip.Prefix;for _,a:=range d.Addresses{if prefix,err:=netip.ParsePrefix(a);err==nil{addresses=append(addresses,prefix)}};i:=control.Interface{Name:d.Name,Index:d.Index,MTU:d.MTU,Flags:net.FlagUp|net.FlagRunning,Addresses:addresses};p.interfaces=append(p.interfaces,adapter.NetworkInterface{Interface:i});if d.Name==defaultName{p.defaultInterface=&i}}
 if p.defaultInterface==nil{return nil,os.ErrNotExist}
 ctx=service.ContextWith[adapter.PlatformInterface](ctx,p)
 options,err:=json.UnmarshalExtendedContext[option.Options](ctx,[]byte(config));if err!=nil{return nil,err}
 instance,err:=box.New(box.Options{Context:ctx,Options:options});if err!=nil{return nil,err}
 counters:=&trafficCounter{};instance.Router().AppendTracker(counters)
 if err=instance.Start();err!=nil{instance.Close();return nil,err};return &Engine{instance:instance,traffic:counters},nil
}
func(e *Engine) Close() error {if e.instance!=nil{err:=e.instance.Close();e.instance=nil;return err};return nil}
func (s *platform) Initialize(networkManager adapter.NetworkManager) error {
	return networkManager.UpdateInterfaces()
}

func (s *platform) UsePlatformAutoDetectInterfaceControl() bool {
	return true
}

func (s *platform) AutoDetectInterfaceControl(fd int) error {
	if !s.protector.Protect(int32(fd)){return os.ErrPermission};return nil
}

func (s *platform) UsePlatformInterface() bool {
	return true
}

func (s *platform) OpenInterface(options *tun.Options, platformOptions option.TunPlatformOptions) (tun.Tun, error) {
	fd,err:=syscall.Dup(s.fd);if err!=nil{return nil,err};options.FileDescriptor=fd;options.Name="KVPN";return tun.New(*options)
}

func (s *platform) ProcessPlatformOptions(options option.TunPlatformOptions) error {
	return nil
}

func (s *platform) UsePlatformDefaultInterfaceMonitor() bool {
	return true
}

func (s *platform) CreateDefaultInterfaceMonitor(logger logger.Logger) tun.DefaultInterfaceMonitor {
	return &monitor{defaultInterface:s.defaultInterface}
}

func (s *platform) UsePlatformNetworkInterfaces() bool {
	return true
}

func (s *platform) NetworkInterfaces() ([]adapter.NetworkInterface, error) {
	return s.interfaces, nil
}

func (s *platform) UnderNetworkExtension() bool {
	return false
}

func (s *platform) NetworkExtensionIncludeAllNetworks() bool {
	return false
}

func (s *platform) ClearDNSCache() {
}

func (s *platform) RequestPermissionForWIFIState() error {
	return nil
}

func (s *platform) UsePlatformWIFIMonitor() bool {
	return false
}

func (s *platform) ReadWIFIState(ctx context.Context) adapter.WIFIState {
	return adapter.WIFIState{}
}

func (s *platform) UsePlatformConnectionOwnerFinder() bool {
	return false
}

func (s *platform) FindConnectionOwner(request *adapter.FindConnectionOwnerRequest) (*adapter.ConnectionOwner, error) {
	return nil, os.ErrInvalid
}

func (s *platform) UsePlatformNotification() bool {
	return false
}

func (s *platform) SendNotification(notification *adapter.Notification) error {
	return nil
}

func (s *platform) CancelNotification(identifier string, typeID int32) error {
	return nil
}

func (s *platform) MyInterfaceAddress() []netip.Addr {
	return nil
}

func (s *platform) UsePlatformNeighborResolver() bool {
	return false
}

func (s *platform) StartNeighborMonitor(listener adapter.NeighborUpdateListener) error {
	return os.ErrInvalid
}

func (s *platform) CloseNeighborMonitor(listener adapter.NeighborUpdateListener) error {
	return nil
}

func (s *platform) UsePlatformShell() bool {
	return false
}

func (s *platform) CheckPlatformShell() error {
	return nil
}

func (s *platform) OpenShellSession(user *adapter.PlatformUser, command string, env []string, term string, rows int32, cols int32) (adapter.ShellSession, error) {
	return nil, os.ErrInvalid
}

func (s *platform) LookupSFTPServer() (string, error) {
	return "", os.ErrInvalid
}

func (s *platform) ReadSystemSSHHostKey() ([]byte, error) {
	return nil, os.ErrInvalid
}

func (s *platform) TailscaleHostname() string {
	return ""
}

func (s *platform) UsePlatformBridge() bool {
	return false
}

func (s *platform) CreateBridge(options adapter.BridgeOptions) (adapter.BridgeSession, error) {
	return nil, os.ErrInvalid
}

func (s *platform) LookupUser(username string) (*adapter.PlatformUser, error) {
	return nil, os.ErrInvalid
}

type monitor struct{defaultInterface *control.Interface}

func (s *monitor) Start() error {
	return nil
}

func (s *monitor) Close() error {
	return nil
}

func (s *monitor) DefaultInterface() *control.Interface {
	return s.defaultInterface
}

func (s *monitor) OverrideAndroidVPN() bool {
	return false
}

func (s *monitor) AndroidVPNEnabled() bool {
	return false
}

func (s *monitor) RegisterCallback(callback tun.DefaultInterfaceUpdateCallback) *list.Element[tun.DefaultInterfaceUpdateCallback] {
	return nil
}

func (s *monitor) UnregisterCallback(element *list.Element[tun.DefaultInterfaceUpdateCallback]) {
}

func (s *monitor) RegisterMyInterface(interfaceName string) {
}

func (s *monitor) MyInterfaces() []string {
	return nil
}

