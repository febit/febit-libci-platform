# Docker images

## Build

Images are assembled from pre-built artifacts; build them first:

```bash
./gradlew :libci-console:bootJar :libci-integration:bootJar :libci-workflow:bootJar
pnpm -C libci-console-ui install && pnpm -C libci-console-ui build
```

Then build images with [`build.sh`](build.sh) (BuildKit-capable CLI required for `COPY --link`):

```bash
docker/build.sh                # all four images (default)
docker/build.sh console        # one image: console | integration | workflow | console-ui | all-in-one
docker/build.sh --help
```

| Target        | Image                         | Needs                                |
|---------------|-------------------------------|--------------------------------------|
| `console`     | `febit/libci-console-api`     | `libci-console/build/libs/*.jar`     |
| `integration` | `febit/libci-integration-api` | `libci-integration/build/libs/*.jar` |
| `workflow`    | `febit/libci-workflow-api`    | `libci-workflow/build/libs/*.jar`    |
| `all-in-one`  | `febit/libci-api`             | all three jars                       |
| `console-ui`  | `febit/libci-console-ui`      | `libci-console-ui/dist`              |

A missing artifact fails at `COPY`. Override image refs with `IMG_CONSOLE_API`, `IMG_INTEGRATION_API`,
`IMG_WORKFLOW_API`, `IMG_ALL_IN_ONE`, `IMG_CONSOLE_UI`; labels with `VERSION` / `REVISION` / `SOURCE`
(default from git); CLI with `DOCKER`; target platform with `PLATFORM`.

## Run

Single-app images default to one app via `LIBCI_APP` and run that jar. `all-in-one` has no default —
pass the app as the first argument:

```bash
docker run --rm febit/libci-console-api                 # LIBCI_APP=console in the image
docker run --rm febit/libci-api workflow                # all-in-one: first arg selects the app
docker run --rm -e SERVER_PORT=9000 febit/libci-console-api console
```

An unrecognized first argument is passed through to the JVM. The API listens on `SERVER_PORT` (default
`8080`) and runs as uid `10001`; actuator endpoints listen on a separate management port configured by
`management.server.port`, while the container health check probes `/readyz` on the application port. With
`--read-only`, mount tmpfs on `/tmp` and `/var/cache/nginx`.

To run hooks before the JVM starts, mount executables into `/docker-entrypoint.d/`: `*.envsh` is
sourced, then `*.sh`, both in lexical order. Hooks cannot change JVM args.

## Verify a build

The image carries a `HEALTHCHECK` that runs `/app/healthcheck.sh` every 15 s after a 45 s start period.
Start the image and read the status the probe reports:

```bash
docker run -d --name libci-probe febit/libci-console-api
docker inspect --format '{{.State.Health.Status}}' libci-probe
docker rm -f libci-probe
```
