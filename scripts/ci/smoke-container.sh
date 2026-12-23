#!/usr/bin/env bash
set -euo pipefail

image=${1:?Pass the locally built HomeLense image}
probe="$(dirname "$0")/smoke-http.mjs"
work_dir=$(mktemp -d "${TMPDIR:-/tmp}/homelense-smoke.XXXXXXXX")
network="homelense-smoke-${work_dir##*.}"
db="$network-db"
app="$network-app"

cleanup() {
  if [[ $1 != 0 ]]; then
    docker logs "$app" >&2 || true
    docker logs "$db" >&2 || true
  fi
  docker rm -fv "$app" "$db" > /dev/null 2>&1 || true
  docker network rm "$network" > /dev/null 2>&1 || true
  rm -f "$work_dir/options.json"
  rmdir "$work_dir"
}
trap 'cleanup "$?"' EXIT

# The database and credentials exist only on this disposable test network.
cat > "$work_dir/options.json" <<'JSON'
{
  "DB_HOST": "core-mariadb",
  "DB_PORT": 3306,
  "DB_NAME": "homelensedb",
  "DB_USER": "homelense_user",
  "DB_PASSWORD": "smoke-test-only"
}
JSON

docker network create "$network" > /dev/null
docker run -d --name "$db" --network "$network" --network-alias core-mariadb \
  -e MARIADB_DATABASE=homelensedb -e MARIADB_USER=homelense_user \
  -e MARIADB_PASSWORD=smoke-test-only -e MARIADB_RANDOM_ROOT_PASSWORD=1 \
  mariadb:11.4 > /dev/null

for ((attempt = 0; attempt < 60; attempt++)); do
  if docker exec "$db" healthcheck.sh --connect --innodb_initialized >/dev/null 2>&1; then
    break
  fi
  sleep 2
done
docker exec "$db" healthcheck.sh --connect --innodb_initialized

docker run -d --name "$app" --network "$network" \
  --mount "type=bind,source=$work_dir/options.json,target=/data/options.json,readonly" \
  -e HOMELENSE_PEER=127.0.0.1 "$image" > /dev/null

# Probe the Linux container on its loopback interface without publishing a port.
check_http() {
  docker run --rm -i --network "container:$app" node:24-alpine \
    node --input-type=module - http://127.0.0.1:8099 "$1" < "$probe"
}
check_http create
docker restart "$app" > /dev/null
check_http verify
