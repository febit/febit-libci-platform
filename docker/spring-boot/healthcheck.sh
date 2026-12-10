#!/bin/sh
set -eu

unset http_proxy https_proxy all_proxy HTTP_PROXY HTTPS_PROXY ALL_PROXY

wget -qO- -T 2 "http://127.0.0.1:${SERVER_PORT}/readyz" >/dev/null
