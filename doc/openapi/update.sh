#!/usr/bin/env bash
set -exo pipefail

ROOT_DIR=$(dirname "$0")
cd "$ROOT_DIR"

gen() { # output base-url [group=v1]
  tmp="$1.tmp"
  local group="${3:-v1}"
  local docs="${2}/v3/api-docs/${group}"
  {
    echo "# Generated from ${docs} — rerun update.sh after API changes."
    curl -fsS "${docs}" | yq -y .
  } > "$tmp"
  mv "$tmp" "$1"
}

gen console-v1.yaml http://localhost:8052
gen integration-webhook-v1.yaml http://localhost:8054
gen integration-runner-coordinator-v4.yaml http://localhost:8054 v4
gen workflow-v1.yaml http://localhost:8051
