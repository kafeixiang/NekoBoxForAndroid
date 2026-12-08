package juicity

import (
	"bytes"
	"context"
	"crypto/sha256"
	"crypto/x509"
	"encoding/base64"
	"encoding/hex"
	"net"
	"os"

	"github.com/sagernet/sing-box/adapter"
	"github.com/sagernet/sing-box/adapter/outbound"
	"github.com/sagernet/sing-box/common/dialer"
	"github.com/sagernet/sing-box/common/tls"
	C "github.com/sagernet/sing-box/constant"
	"github.com/sagernet/sing-box/log"
	"github.com/sagernet/sing/common/bufio"
	E "github.com/sagernet/sing/common/exceptions"
	"github.com/sagernet/sing/common/logger"
	M "github.com/sagernet/sing/common/metadata"
	N "github.com/sagernet/sing/common/network"

	"github.com/exclavenetwork/sing-juicity"
	"github.com/gofrs/uuid/v5"
	"libcore/plugin/pluginoption"
)

func RegisterOutbound(registry *outbound.Registry) {
	outbound.Register[pluginoption.JuicityOutboundOptions](registry, pluginoption.TypeJuicity, NewOutbound)
}

var (
	_ adapter.Outbound                = (*Outbound)(nil)
	_ adapter.OutboundWithMultiplex   = (*Outbound)(nil)
	_ adapter.InterfaceUpdateListener = (*Outbound)(nil)
	_ adapter.IdleConnectionKeeper    = (*Outbound)(nil)
)

type Outbound struct {
	outbound.Adapter
	logger logger.ContextLogger
	client *juicity.Client
}

func NewOutbound(ctx context.Context, router adapter.Router, logger log.ContextLogger, tag string, options pluginoption.JuicityOutboundOptions) (adapter.Outbound, error) {
	if options.TLS == nil || !options.TLS.Enabled {
		return nil, C.ErrTLSRequired
	}
	outboundDialer, err := dialer.NewWithOptions(dialer.Options{
		Context:        ctx,
		Options:        options.DialerOptions,
		RemoteIsDomain: options.ServerIsDomain(),
	})
	if err != nil {
		return nil, err
	}
	if options.TLS.ALPN == nil { // not len(options.TLS.ALPN) > 0
		options.TLS.ALPN = []string{"h3"}
	}
	tlsConfig, err := tls.NewSTDClient(ctx, logger, options.Server, *options.TLS)
	if err != nil {
		return nil, err
	}
	if options.PinCertSha256 != "" {
		pinCertSha256, err := tryDecodeBase64(options.PinCertSha256)
		if err != nil {
			return nil, E.Cause(err, "decode pin cert sha256")
		}
		stdTLSConfig, _ := tlsConfig.STDConfig()
		stdTLSConfig.VerifyPeerCertificate = func(rawCerts [][]byte, verifiedChains [][]*x509.Certificate) error {
			peerHash := certChainHash(rawCerts)
			if !bytes.Equal(pinCertSha256, peerHash) {
				return E.New("peer cert hash mismatch")
			}
			return nil
		}
		stdTLSConfig.InsecureSkipVerify = true
	}
	uuidInstance, err := uuid.FromString(options.UUID)
	if err != nil {
		return nil, err
	}
	client, err := juicity.NewClient(juicity.ClientOptions{
		Context:       ctx,
		Dialer:        outboundDialer,
		ServerAddress: options.Build(),
		TLSConfig:     tlsConfig,
		UUID:          uuidInstance,
		Password:      options.Password,
	})
	if err != nil {
		return nil, err
	}
	return &Outbound{
		Adapter: outbound.NewAdapterWithDialerOptions(pluginoption.TypeJuicity, tag, []string{N.NetworkTCP, N.NetworkUDP}, options.DialerOptions),
		logger:  logger,
		client:  client,
	}, nil
}

func (o *Outbound) Close() error {
	return o.client.CloseWithError(os.ErrClosed)
}

func (o *Outbound) DialContext(ctx context.Context, network string, destination M.Socksaddr) (net.Conn, error) {
	switch network {
	case N.NetworkTCP:
		ctx, metadata := adapter.ExtendContext(ctx)
		metadata.Outbound = o.Tag()
		metadata.Destination = destination
		o.logger.InfoContext(ctx, "outbound connection to ", destination)
		return o.client.DialConn(ctx, destination)
	case N.NetworkUDP:
		ctx, metadata := adapter.ExtendContext(ctx)
		metadata.Outbound = o.Tag()
		metadata.Destination = destination
		o.logger.InfoContext(ctx, "outbound packet connection to ", destination)
		packetConn, err := o.ListenPacket(ctx, destination)
		if err != nil {
			return nil, err
		}
		return bufio.NewBindPacketConn(packetConn, destination), nil
	default:
		return nil, E.Extend(N.ErrUnknownNetwork, network)
	}
}

func (o *Outbound) ListenPacket(ctx context.Context, destination M.Socksaddr) (net.PacketConn, error) {
	return o.client.ListenPacket(ctx, destination)
}

func (o *Outbound) InterfaceUpdated(ctx context.Context) {
	_ = o.client.CloseWithError(E.New("network changed"))
}

func (o *Outbound) MultiplexEnabled() bool {
	return true
}

func (o *Outbound) SetKeepIdleConnections(keep bool) {
	o.client.SetKeepIdleConnections(keep)
}

func (o *Outbound) CloseIdleConnections() {
	o.client.CloseIdleConnections()
}

func (o *Outbound) Start(stage adapter.StartStage, scope *adapter.Scope) error {
	if stage != adapter.StartStateInitialize {
		return nil
	}
	scope.Add(func() error {
		return o.client.CloseWithError(os.ErrClosed)
	})
	return nil
}

// https://github.com/juicity/juicity/blob/412dbe43e091788c5464eb2d6e9c169bdf39f19c/cmd/client/run.go#L86-L96
func tryDecodeBase64(raw string) ([]byte, error) {
	var errors []error
	var b []byte
	b, err := base64.URLEncoding.DecodeString(raw)
	if err == nil {
		return b, nil
	}
	errors = append(errors, err)
	b, err = base64.RawURLEncoding.DecodeString(raw)
	if err == nil {
		return b, nil
	}
	errors = append(errors, err)
	b, err = base64.StdEncoding.DecodeString(raw)
	if err == nil {
		return b, nil
	}
	errors = append(errors, err)
	b, err = base64.RawStdEncoding.DecodeString(raw)
	if err == nil {
		return b, nil
	}
	errors = append(errors, err)
	b, err = hex.DecodeString(raw)
	if err == nil {
		return b, nil
	}
	errors = append(errors, err)
	return nil, E.Cause(E.Errors(errors...), "try decoding base64")
}

func certChainHash(rawCerts [][]byte) []byte {
	var chainHash []byte
	for _, cert := range rawCerts {
		certHash := sha256.Sum256(cert)
		if chainHash == nil {
			chainHash = certHash[:]
		} else {
			newHash := sha256.Sum256(append(chainHash, certHash[:]...))
			chainHash = newHash[:]
		}
	}
	return chainHash
}
