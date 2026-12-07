#!/bin/bash

chmod -R 777 .build 2>/dev/null
rm -rf .build 2>/dev/null

export CGO_CFLAGS_ALLOW=".*"
export CGO_CPPFLAGS_ALLOW=".*"
export CGO_CXXFLAGS_ALLOW=".*"
export CGO_LDFLAGS_ALLOW=".*"

GOBIN=$(go env GOBIN)
if [ -z "$GOBIN" ]; then
    GOPATH=$(go env GOPATH)
    GOBIN="${GOPATH%%:*}/bin"
fi

export PATH="$GOBIN:$PATH"

# Install sagernet/gomobile
MARKER="$GOBIN/.gomobile-sagernet-v0.1.13"
if [ ! -f "$GOBIN/gomobile" ] || [ ! -f "$GOBIN/gobind" ] || [ ! -f "$MARKER" ]; then
    echo ">> Installing github.com/sagernet/gomobile@v0.1.13..."
    go install -v github.com/sagernet/gomobile/cmd/gomobile@v0.1.13 || exit 1
    go install -v github.com/sagernet/gomobile/cmd/gobind@v0.1.13 || exit 1
    touch "$MARKER"
fi

gomobile init || exit 1
