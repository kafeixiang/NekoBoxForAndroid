package libcore

import (
	"path/filepath"
	"sync"
	"sync/atomic"
	"testing"

	"golang.org/x/sys/unix"
)

func TestServeProtectConcurrent(t *testing.T) {
	socketPath := filepath.Join(t.TempDir(), "protect_path")
	var protected atomic.Int32

	closer, err := serveProtect(socketPath, func(fd int) error {
		protected.Add(1)
		return nil
	})
	if err != nil {
		t.Fatalf("serveProtect: %v", err)
	}
	defer closer.Close()

	const workers = 64
	var wg sync.WaitGroup
	errs := make(chan error, workers)

	for i := 0; i < workers; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			fd, err := unix.Socket(unix.AF_INET, unix.SOCK_STREAM, 0)
			if err != nil {
				errs <- err
				return
			}
			defer unix.Close(fd)
			if err := sendFdToProtect(fd, socketPath); err != nil {
				errs <- err
			}
		}()
	}

	wg.Wait()
	close(errs)

	for err := range errs {
		t.Fatalf("concurrent sendFdToProtect failed: %v", err)
	}
	if got := protected.Load(); got != workers {
		t.Fatalf("expected %d protected fds, got %d", workers, got)
	}
}
