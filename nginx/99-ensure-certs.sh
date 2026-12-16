#!/bin/sh
set -eu
CERT_DIR="/etc/nginx/certs"
mkdir -p "$CERT_DIR"
if [ ! -f "$CERT_DIR/server.crt" ] || [ ! -f "$CERT_DIR/server.key" ]; then
  echo "Generating fallback self-signed TLS certificate in $CERT_DIR (mount real certs in production)..."
  openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
    -keyout "$CERT_DIR/server.key" \
    -out "$CERT_DIR/server.crt" \
    -subj "/CN=bootfeet.local/O=BOOTFETE/C=IN"
  chmod 600 "$CERT_DIR/server.key"
fi
