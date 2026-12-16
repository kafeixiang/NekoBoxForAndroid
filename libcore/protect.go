package libcore

import (
	"errors"
	"fmt"
	"io"
	"net"
	"os"
	"time"

	"golang.org/x/sys/unix"
)

type protectListener struct {
	*net.UnixListener
	path string
}

func (l *protectListener) Close() error {
	err := l.UnixListener.Close()
	_ = os.Remove(l.path)
	return err
}

func serveProtect(path string, protectCtl func(fd int) error) (io.Closer, error) {
	_ = os.Remove(path)
	l, err := net.ListenUnix("unix", &net.UnixAddr{Name: path, Net: "unix"})
	if err != nil {
		return nil, err
	}
	_ = os.Chmod(path, 0o777)

	go func() {
		for {
			c, err := l.AcceptUnix()
			if err != nil {
				return
			}
			go handleProtectConn(c, protectCtl)
		}
	}()

	return &protectListener{UnixListener: l, path: path}, nil
}

func handleProtectConn(c *net.UnixConn, protectCtl func(fd int) error) {
	defer c.Close()
	_ = c.SetDeadline(time.Now().Add(5 * time.Second))

	fds, err := recvProtectFds(c)
	for _, fd := range fds {
		defer unix.Close(fd)
	}
	if err != nil || len(fds) != 1 {
		_, _ = c.Write([]byte{0})
		return
	}

	if protectCtl != nil {
		if err := protectCtl(fds[0]); err != nil {
			_, _ = c.Write([]byte{0})
			return
		}
	}
	_, _ = c.Write([]byte{1})
}

func recvProtectFds(c *net.UnixConn) ([]int, error) {
	rawConn, err := c.SyscallConn()
	if err != nil {
		return nil, err
	}

	dummy := make([]byte, 1)
	oob := make([]byte, unix.CmsgSpace(4))
	var (
		oobn    int
		recvErr error
	)

	// Wait via Go's netpoller when the non-blocking UnixConn has not yet received the SCM_RIGHTS message.
	err = rawConn.Read(func(sockFd uintptr) bool {
		var rErr error
		_, oobn, _, _, rErr = unix.Recvmsg(int(sockFd), dummy, oob, 0)
		if errors.Is(rErr, unix.EAGAIN) || errors.Is(rErr, unix.EWOULDBLOCK) || errors.Is(rErr, unix.EINTR) {
			return false
		}
		recvErr = rErr
		return true
	})
	if err != nil {
		return nil, err
	}
	if recvErr != nil {
		return nil, recvErr
	}
	if oobn <= 0 {
		return nil, fmt.Errorf("empty protect control message")
	}

	msgs, err := unix.ParseSocketControlMessage(oob[:oobn])
	if err != nil {
		return nil, err
	}
	if len(msgs) != 1 {
		return nil, fmt.Errorf("invalid msgs count: %d", len(msgs))
	}
	fds, err := unix.ParseUnixRights(&msgs[0])
	if err != nil {
		return nil, err
	}
	if len(fds) != 1 {
		return fds, fmt.Errorf("invalid fds count: %d", len(fds))
	}
	return fds, nil
}
