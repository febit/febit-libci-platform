#!/bin/sh
set -eu

usage() {
  cat <<'EOF'
usage: docker/build.sh [console|integration|workflow|all-in-one|console-ui|all]

Assemble images from pre-built artifacts; nothing is compiled here. `.dockerignore` decides what
enters the build context.

  console | integration | workflow   per-application image (Dockerfile.spring-boot)
  all-in-one                     one image carrying all three applications; its entrypoint picks
                                 one per container (Dockerfile.spring-boot-all-in-one)
  console-ui                     static UI served by nginx
  all                            console + integration + workflow + console-ui (default)
  -h, --help                     show this help

Prerequisites:
  BuildKit-capable builder (COPY --link / --chmod)
  console | integration | workflow   ./gradlew :libci-<app>:bootJar
  all-in-one                     all three bootJars
  console-ui                     pnpm -C libci-console-ui install && pnpm -C libci-console-ui build

Overridable:
  IMG_CONSOLE_API / IMG_INTEGRATION_API / IMG_WORKFLOW_API / IMG_ALL_IN_ONE / IMG_CONSOLE_UI
                                     image refs (default: febit/libci-console-api /
                                     febit/libci-integration-api / febit/libci-workflow-api /
                                     febit/libci-api / febit/libci-console-ui)
  VERSION / REVISION / SOURCE        OCI labels (default: derived from git)
  DOCKER                             BuildKit-capable container CLI (default: docker)
  PLATFORM                           target platform, e.g. linux/amd64 (default: build host)
EOF
}

root=$(CDPATH='' cd -- "$(dirname -- "$0")/.." && pwd)

docker_cli="${DOCKER:-docker}"
platform="${PLATFORM:-}"
img_console_api="${IMG_CONSOLE_API:-febit/libci-console-api}"
img_integration_api="${IMG_INTEGRATION_API:-febit/libci-integration-api}"
img_workflow_api="${IMG_WORKFLOW_API:-febit/libci-workflow-api}"
img_all_in_one="${IMG_ALL_IN_ONE:-febit/libci-api}"
img_console_ui="${IMG_CONSOLE_UI:-febit/libci-console-ui}"

version="${VERSION:-$(git -C "$root" describe --tags --always --dirty 2>/dev/null || echo dev)}"
revision="${REVISION:-$(git -C "$root" rev-parse --short HEAD 2>/dev/null || echo unknown)}"
source_url="${SOURCE:-$(git -C "$root" remote get-url origin 2>/dev/null | sed -E 's#^[^@]*@([^:]+):#https://\1/#; s#^ssh://[^@]*@([^/]+)/#https://\1/#; s#\.git$##' || true)}"

require_jar() {
  [ -f "$root/$1" ] || { echo "missing artifact: $1 (build it first)" >&2; exit 1; }
}

run_build() { # dockerfile image [build-args...]
  dockerfile=$1
  image=$2
  shift 2
  set -- --build-arg VERSION="$version" \
    --build-arg REVISION="$revision" \
    --build-arg SOURCE="$source_url" \
    "$@" \
    -f "$dockerfile" \
    -t "$image" \
    "$root"
  if [ -n "$platform" ]; then
    set -- --platform "$platform" "$@"
  fi
  "$docker_cli" build "$@"
}

build_app() { # app image app_name app_description
  app=$1
  require_jar "libci-$app/build/libs/libci-$app.jar"
  run_build "$root/docker/Dockerfile.spring-boot" "$2" \
    --build-arg APP="$app" \
    --build-arg APP_NAME="$3" \
    --build-arg APP_DESCRIPTION="$4"
}

build_console() {
  build_app console "$img_console_api" \
    "LibCI Console API" "LibCI console management and control APIs (Spring Boot)"
}

build_integration() {
  build_app integration "$img_integration_api" \
    "LibCI Integration API" "LibCI integration service: webhooks, runner coordinator (Spring Boot)"
}

build_workflow() {
  build_app workflow "$img_workflow_api" \
    "LibCI Workflow API" "LibCI workflow engine: pipeline state machine, guard, cleanup (Spring Boot)"
}

build_all_in_one() {
  require_jar libci-console/build/libs/libci-console.jar
  require_jar libci-integration/build/libs/libci-integration.jar
  require_jar libci-workflow/build/libs/libci-workflow.jar
  run_build "$root/docker/Dockerfile.spring-boot-all-in-one" "$img_all_in_one"
}

build_console_ui() {
  [ -d "$root/libci-console-ui/dist" ] \
    || { echo "missing artifact: libci-console-ui/dist (run pnpm -C libci-console-ui build first)" >&2; exit 1; }
  run_build "$root/docker/Dockerfile.console-ui" "$img_console_ui"
}

[ $# -le 1 ] || { usage >&2; exit 2; }

case "${1:-all}" in
  console)      build_console ;;
  integration)  build_integration ;;
  workflow)     build_workflow ;;
  all-in-one)   build_all_in_one ;;
  console-ui)   build_console_ui ;;
  all)          build_console; build_integration; build_workflow; build_console_ui ;;
  -h|--help)    usage; exit 0 ;;
  *)            usage >&2; exit 2 ;;
esac
