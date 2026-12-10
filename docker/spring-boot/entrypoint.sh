#!/bin/sh
set -eu

log() { printf '%s: %s\n' "$0" "$*"; }

# argv: [console|integration|workflow] [args...]
app=
if [ "$#" -gt 0 ]; then
  case "$1" in
    console|integration|workflow) app=$1; shift ;;
  esac
fi
if [ -z "$app" ]; then app=${LIBCI_APP:-}; fi
if [ -z "$app" ]; then
  log "usage: $0 [console|integration|workflow] [args...] (no default app set)"
  exit 2
fi
jar="/app/$app.jar"
[ -f "$jar" ] || { log "missing application jar: $jar"; exit 1; }

# Function scope keeps a sourced .envsh from overwriting the JVM argv.
run_hooks() {
  for hook in /docker-entrypoint.d/*; do
    [ -f "$hook" ] || continue
    if [ ! -x "$hook" ]; then
      log "ignoring $hook: not executable"
      continue
    fi
    case "$hook" in
      *.envsh|*.sh) ;;
      *) log "ignoring $hook: not a .sh or .envsh" ;;
    esac
  done

  for hook in /docker-entrypoint.d/*.envsh; do
    if [ ! -f "$hook" ] || [ ! -x "$hook" ]; then
      continue
    fi
    log "sourcing $hook"
    # shellcheck source=/dev/null
    . "$hook"
  done

  for hook in /docker-entrypoint.d/*.sh; do
    if [ ! -f "$hook" ] || [ ! -x "$hook" ]; then
      continue
    fi
    log "running $hook"
    "$hook"
  done
}

if [ -d /docker-entrypoint.d ] && [ ! -r /docker-entrypoint.d ]; then
  log "skipping hooks: /docker-entrypoint.d is not readable"
fi
run_hooks "$@"

# -f: a literal * in JAVA_OPTS must not expand
set -f
# shellcheck disable=SC2086
exec java ${JAVA_OPTS:-} -jar "$jar" "$@"
