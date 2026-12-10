#!/bin/sh
#
# Quickstart provisioning, run by the one-shot `quickstart-init` service: seed the
# demo repository in the bundled Gitea, store its clone credential and register its
# webhook against the console; register the Gitea OAuth client and enable quick link
# on the demo git instance. Idempotent — safe to re-run.
#
# The demo git instance/repo point at Gitea via db/demo (credentials are filled in here);
# the runner uses the static config in runner/config.toml. It is not provisioned here.
set -eu

# --- console API ----------------------------------------------------------------
CONSOLE_URL=${CONSOLE_URL:-http://console-api:8082}
# Browser origin served by the gateway; Gitea redirects OAuth callbacks here.
CONSOLE_UI_URL=${CONSOLE_UI_URL:-http://localhost:8060}
# The built-in admin account (db/migration/V20260606_1405__iam_data.sql), not the
# demo login su.wan: only `admin` carries libci:any:admin.
ADMIN_USER=${ADMIN_USER:-admin}
ADMIN_PASS=${ADMIN_PASS:-admin}

# --- Gitea ----------------------------------------------------------------------
# GITEA_API_URL is what the platform and runner use over the compose network;
# GITEA_UI_URL is the browser entry point.
GITEA_UI_URL=${GITEA_UI_URL:-http://localhost:3000}
GITEA_API_URL=${GITEA_API_URL:-http://gitea:3000}
GITEA_ADMIN_USER=${GITEA_ADMIN_USER:-libci-admin}
GITEA_ADMIN_PASS=${GITEA_ADMIN_PASS:-libci}
GITEA_ORG=${GITEA_ORG:-demo}
GITEA_REPO=${GITEA_REPO:-libci-platform}
GITEA_OAUTH_APP=${GITEA_OAUTH_APP:-libci-quickstart}
GITEA_BOT_PREFIX=${GITEA_BOT_PREFIX:-libci-bot-}
GITEA_BOT_EMAIL_SUFFIX=${GITEA_BOT_EMAIL_SUFFIX:-@example.com}
OAUTH_REDIRECT_URI=${CONSOLE_UI_URL%/}/-/oauth/gitea/callback

# --- demo rows the script touches (IDs fixed by db/demo) ------------------------
GIT_INSTANCE_ID=${GIT_INSTANCE_ID:-9101}
GIT_REPO_ID=${GIT_REPO_ID:-9201}
PROJECT_ID=${PROJECT_ID:-1001}
WEBHOOK_ID=${WEBHOOK_ID:-1401}

require() { command -v "$1" >/dev/null 2>&1 || { echo "missing: $1" >&2; exit 1; }; }
require curl
require jq

TOKEN=""
# Gitea returns a PAT's value only on create; resolve each once and re-store it after rotation.
GITEA_TOKEN=""
GITEA_ADMIN_TOKEN=""

console() { # method path [json]
  local c_method="$1" c_path="$2" c_json="${3:-}"
  set -- -fsS -X "$c_method" "$CONSOLE_URL$c_path"
  if [ -n "$c_json" ]; then
    set -- "$@" -H 'Content-Type: application/json' -d "$c_json"
  fi
  if [ -n "$TOKEN" ]; then
    set -- "$@" -H "Authorization: Bearer $TOKEN"
  fi
  curl "$@"
}

gitea_api() { # method path [json]
  local g_method="$1" g_path="$2" g_json="${3:-}"
  set -- -fsS -u "$GITEA_ADMIN_USER:$GITEA_ADMIN_PASS" -X "$g_method" "$GITEA_API_URL$g_path"
  if [ -n "$g_json" ]; then
    set -- "$@" -H 'Content-Type: application/json' -d "$g_json"
  fi
  curl "$@"
}

login() {
  echo "== logging in as $ADMIN_USER =="
  local resp
  resp=$(console POST /api/v1/auth/login "{\"username\":\"$ADMIN_USER\",\"password\":\"$ADMIN_PASS\"}")
  TOKEN=$(echo "$resp" | jq -r '.data.token')
  if [ -z "$TOKEN" ] || [ "$TOKEN" = "null" ]; then
    echo "login failed" >&2
    exit 1
  fi
}

gitea_token() { # name scopes-json
  # Listing reports an empty sha1, so reuse only a non-empty value; otherwise drop and
  # create a fresh token (its plaintext is returned once).
  local name="$1" scopes="$2" token
  token=$(curl -fsS -u "$GITEA_ADMIN_USER:$GITEA_ADMIN_PASS" \
    "$GITEA_API_URL/api/v1/users/$GITEA_ADMIN_USER/tokens" \
    | jq -r --arg n "$name" '.[] | select(.name==$n) | .sha1' | head -1)
  if [ -n "$token" ] && [ "$token" != "null" ]; then
    printf '%s' "$token"
    return
  fi
  curl -sS -o /dev/null -X DELETE -u "$GITEA_ADMIN_USER:$GITEA_ADMIN_PASS" \
    "$GITEA_API_URL/api/v1/users/$GITEA_ADMIN_USER/tokens/$name" || true
  curl -fsS -u "$GITEA_ADMIN_USER:$GITEA_ADMIN_PASS" \
    -H 'Content-Type: application/json' \
    -d "$(jq -n --arg n "$name" --argjson s "$scopes" '{name:$n, scopes:$s}')" \
    "$GITEA_API_URL/api/v1/users/$GITEA_ADMIN_USER/tokens" \
    | jq -r '.sha1'
}

ensure_demo_repo() {
  echo "== seeding Gitea $GITEA_ORG/$GITEA_REPO =="
  gitea_api POST /api/v1/orgs "{\"username\":\"$GITEA_ORG\"}" || true
  gitea_api POST "/api/v1/orgs/$GITEA_ORG/repos" \
    "{\"name\":\"$GITEA_REPO\",\"auto_init\":true,\"private\":false}" || true

  echo "== seeding .libci.yaml =="
  local payload
  payload=$(printf '%s' 'stages:
  - build

build:
  stage: build
  image: alpine:3
  script:
    - echo "hello from LibCI"
' | base64 | tr -d '\n')
  gitea_api POST "/api/v1/repos/$GITEA_ORG/$GITEA_REPO/contents/.libci.yaml" \
    "$(jq -n --arg c "$payload" '{message:"chore: seed pipeline profile", content:$c, branch:"main"}')" \
    || true
}

set_repo_credential() {
  # db/demo ships the repo without a credential: clones would authenticate anonymously and any
  # non-public repo breaks the pipeline. Store the admin PAT as an HTTP password credential;
  # the console encrypts it for the runner/coordinator.
  echo "== storing repo access credential =="
  local payload
  payload=$(jq -n --arg u "$GITEA_ADMIN_USER" --arg p "$GITEA_TOKEN" \
    '{username: $u, password: $p}')
  console PUT "/api/v1/git-repos/$GIT_REPO_ID/credentials/password" "$payload" >/dev/null
}

register_oauth_app() {
  # Gitea never returns client_secret on read; replace the demo app and store the fresh
  # pair with the instance so both sides stay in sync across re-runs.
  echo "== registering Gitea OAuth app $GITEA_OAUTH_APP ==" >&2
  local id
  id=$(gitea_api GET /api/v1/user/applications/oauth2 \
    | jq -r --arg n "$GITEA_OAUTH_APP" '.[] | select(.name==$n) | .id' | head -1)
  if [ -n "$id" ] && [ "$id" != "null" ]; then
    gitea_api DELETE "/api/v1/user/applications/oauth2/$id" >/dev/null
  fi
  gitea_api POST /api/v1/user/applications/oauth2 \
    "$(jq -n --arg n "$GITEA_OAUTH_APP" --arg uri "$OAUTH_REDIRECT_URI" \
       '{name:$n, redirect_uris:[$uri], confidential_client:true}')"
}

enable_quick_link() { # oauth-app-json
  echo "== enabling quick link on git instance $GIT_INSTANCE_ID =="
  local base="/api/v1/admin/git-instances/$GIT_INSTANCE_ID"
  local app="$1" client_id client_secret payload
  client_id=$(echo "$app" | jq -r '.client_id')
  client_secret=$(echo "$app" | jq -r '.client_secret')
  if [ -z "$client_id" ] || [ "$client_id" = "null" ] || [ -z "$client_secret" ] || [ "$client_secret" = "null" ]; then
    echo "Gitea OAuth app returned no client credentials" >&2
    exit 1
  fi
  payload=$(jq -n --arg id "$client_id" --arg secret "$client_secret" \
    '{clientId:$id, clientSecret:$secret}')
  console PUT "$base/oauth-credential" "$payload" >/dev/null
  payload=$(jq -n --arg u "$GITEA_ADMIN_USER" --arg token "$GITEA_ADMIN_TOKEN" \
    '{username:$u, accessToken:$token}')
  console PUT "$base/admin-credential" "$payload" >/dev/null
  payload=$(jq -n --arg prefix "$GITEA_BOT_PREFIX" --arg suffix "$GITEA_BOT_EMAIL_SUFFIX" \
    '{giteaBot:{usernamePrefix:$prefix, emailSuffix:$suffix}}')
  console PUT "$base/quick-link-config" "$payload" >/dev/null
  console POST "$base/quick-link/enable" >/dev/null
}

prune_stale_webhooks() {
  # The console matches hooks by URL: a hook registered against an older integration address
  # (e.g. the published localhost port) survives re-runs as a dead duplicate that fails every
  # delivery. Drop any hook on the integration path that is not the current in-network URL.
  echo "== pruning stale integ webhooks =="
  local id
  gitea_api GET "/api/v1/repos/$GITEA_ORG/$GITEA_REPO/hooks" \
    | jq -r '.[] | select(.config.url | test("/api/v1/integ/webhooks/gitea$"))
             | select(.config.url | startswith("http://gateway:8064") | not) | .id' \
    | while read -r id; do
        gitea_api DELETE "/api/v1/repos/$GITEA_ORG/$GITEA_REPO/hooks/$id" >/dev/null || true
      done
}

reconcile_webhook() {
  echo "== reconciling webhook $WEBHOOK_ID into Gitea =="
  curl -fsS -X POST "$CONSOLE_URL/api/v1/projects/$PROJECT_ID/gitea/webhooks/reconcile" \
    -H "Authorization: Bearer $TOKEN" \
    -H "X-LibCI-Gitea-Token: $GITEA_TOKEN" \
    -H 'Content-Type: application/json' \
    -d "{\"gitInstanceId\":\"$GIT_INSTANCE_ID\",\"owner\":\"$GITEA_ORG\",\"repo\":\"$GITEA_REPO\",\"webhookId\":$WEBHOOK_ID}"
}

set_webhook_events() {
  # db/demo seeds only ["push"], which filters out tag actions; the demo needs both paths.
  # EventAction values must match GitEventKind (push / tag_created / tag_removed).
  echo "== subscribing webhook $WEBHOOK_ID to push and tag events =="
  console PUT "/api/v1/git-webhooks/$WEBHOOK_ID" \
    '{"events":["push","tag_created","tag_removed"]}' >/dev/null
}

login
GITEA_TOKEN=$(gitea_token "libci-quickstart" '["read:repository","write:repository"]')
GITEA_ADMIN_TOKEN=$(gitea_token "libci-quickstart-admin" '["write:admin"]')
OAUTH_APP=$(register_oauth_app)
ensure_demo_repo
set_repo_credential
enable_quick_link "$OAUTH_APP"
prune_stale_webhooks
reconcile_webhook
set_webhook_events

echo "== done =="
echo "  Gitea UI:    $GITEA_UI_URL  (login $GITEA_ADMIN_USER / $GITEA_ADMIN_PASS)"
echo "  Console:     $CONSOLE_URL  (quick link enabled on git instance $GIT_INSTANCE_ID)"
