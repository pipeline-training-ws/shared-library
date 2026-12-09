#!/usr/bin/env bash
# resources/scripts/deploy_gate.sh
# Contract: stdout = one JSON line {app,env,sha,allowed,reason}; logs -> stderr.
set -euo pipefail
: "${APP_NAME:?}" "${TARGET_ENV:?}" "${GIT_SHA:?}"

log() { echo "[deploy_gate] $*" >&2; }

log "evaluating ${APP_NAME} -> ${TARGET_ENV}"

allowed=true
reason="ok"
if [[ "${TARGET_ENV}" == "prod" && "${GIT_BRANCH:-}" != "main" ]]; then
  allowed=false
  reason="prod deploys only from main"
fi

jq -cn --arg app "$APP_NAME" --arg env "$TARGET_ENV" --arg sha "$GIT_SHA" \
       --argjson allowed "$allowed" --arg reason "$reason" \
  '{app:$app, env:$env, sha:$sha, allowed:$allowed, reason:$reason}'
