#!/usr/bin/env bash
# Usage: ./scripts/verify.sh [phase|group]; without an argument it runs every phase in PHASES order.
set -uo pipefail

cd "$(dirname "$0")/.."
LOG="/tmp/libci-ui-verify.log"
: > "$LOG"

# Phase names must match package.json script names; order is execution order.
GATE_PHASES=(typecheck lint fmt:check license:check lint:style i18n:audit)
PHASES=("${GATE_PHASES[@]}" test build)

# Optional phases are excluded from `all` and must be named explicitly (test:e2e is local-only).
OPTIONAL_PHASES=(test:browser test:e2e)

export PATH="$(pwd)/node_modules/.bin:$PATH"
# CI=true is required: without it vitest enters watch mode and hangs.
export CI=true

phase_cmd() {
  node -e "process.stdout.write(require('./package.json').scripts[process.argv[1]] ?? '')" "$1"
}

run() {
  local name="$1" cmd="$2"
  echo "==> [$name] $cmd" | tee -a "$LOG"
  if bash -c "$cmd" >> "$LOG" 2>&1; then
    echo "==> [$name] PASS" | tee -a "$LOG"
  else
    echo "==> [$name] FAIL" | tee -a "$LOG"
    echo "---- log: $LOG (tail) ----" | tee -a "$LOG"
    tail -40 "$LOG"
    exit 1
  fi
}

run_phase() {
  local name="$1" cmd
  cmd="$(phase_cmd "$name")"
  if [[ -z "$cmd" ]]; then
    echo "阶段 $name 未在 package.json 定义" >&2
    exit 2
  fi
  run "$name" "$cmd"
}

run_group() {
  local phase
  for phase in "$@"; do run_phase "$phase"; done
}

is_phase() {
  local phase
  for phase in "${PHASES[@]}" "${OPTIONAL_PHASES[@]}"; do
    [[ "$phase" == "$1" ]] && return 0
  done
  return 1
}

# CI calls `gate` and nothing else from the check stage: the phase list lives only here, so adding a
# gate phase must not require editing .libci/rules/check.yml.
case "${1:-all}" in
  all)  run_group "${PHASES[@]}" ;;
  gate) run_group "${GATE_PHASES[@]}" ;;
  *)
    if is_phase "${1:-}"; then
      run_phase "$1"
    else
      echo "未知阶段: ${1:-}（可选: ${PHASES[*]} ${OPTIONAL_PHASES[*]} | all | gate）" >&2
      exit 2
    fi
    ;;
esac

echo "=== 全部通过 ✔  (log: $LOG) ==="
