#!/usr/bin/env bash
# Pone en marcha en este servidor una versión publicada por el CI.
#
#   bash scripts/deploy.sh sha-1a2b3c4
#
# GitHub lo ejecuta por SSH con una llave que solo permite este script (ver
# docs/despliegue.md); la versión llega en SSH_ORIGINAL_COMMAND.
#
# Respalda la base, cambia de versión y comprueba que responda. Si falla, vuelve
# a la anterior. La salida se ve en GitHub, que es público: el detalle de cada
# paso queda solo aquí, en .deploy/deploy.log.
set -euo pipefail
umask 077

REGISTRY=ghcr.io/diazperillaj
SERVICES="backend chatbot web"
KEEP_BACKUPS=10
HEALTH_TIMEOUT=120
LOG=.deploy/deploy.log
HEALTH_PATHS="/api/v1/health /chat/health"

say() {
  printf '%s\n' "$*" || true
  printf '%s %s\n' "$(date '+%F %T')" "$*" >> "$LOG"
}

fail() {
  say "ERROR: $*"
  exit 1
}

# Versión en uso según .env (vacío si nunca se ha desplegado así)
current_tag() {
  sed -n 's/^IMAGE_TAG=//p' .env | tail -n 1
}

set_tag() {
  if grep -q '^IMAGE_TAG=' .env; then
    sed -i "s/^IMAGE_TAG=.*/IMAGE_TAG=$1/" .env
  else
    printf '\nIMAGE_TAG=%s\n' "$1" >> .env
  fi
}

# Revisión de las migraciones: cambia si el despliegue modificó la base
db_revision() {
  docker compose exec -T db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At \
    -c "SELECT version_num FROM public.alembic_version" \
    -c "SELECT version_num FROM chat.alembic_version"' 2>> "$LOG"
}

backup() {
  local file
  file="backups/auto_$(date +%Y%m%d_%H%M%S)_$1.dump"
  mkdir -p backups
  docker compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' \
    > "$file" 2>> "$LOG" || return 1
  # Leerlo completo: un archivo cortado también tiene un índice válido
  docker compose exec -T db pg_restore -f /dev/null < "$file" >> "$LOG" 2>&1 || return 1
  say "Respaldo verificado: $file"
  # Solo se rotan los respaldos automáticos; los manuales no se tocan
  find backups -maxdepth 1 -name 'auto_*.dump' | sort -r \
    | tail -n "+$((KEEP_BACKUPS + 1))" | xargs -r rm --
}

# --keep conserva los archivos modificados en el servidor y se detiene si chocan
switch_code() {
  # Sin refrescar, un simple cambio de dueño o fecha contaría como modificación
  git update-index -q --refresh >> "$LOG" 2>&1 || true
  git reset -q --keep "$1" >> "$LOG" 2>&1
}

start() {
  set_tag "$1" && docker compose up -d --no-build >> "$LOG" 2>&1
}

# Conserva solo la versión en uso y la anterior: las demás siguen en GHCR
clean_images() {
  local service
  for service in $SERVICES; do
    docker image ls --format '{{.Repository}}:{{.Tag}}' "$REGISTRY/shaya-$service" \
      | grep -v -e ":$1\$" -e ":$2\$" | xargs -r docker rmi >> "$LOG" 2>&1 || true
  done
}

running_tag_is() {
  local service id
  for service in $SERVICES; do
    id=$(docker compose ps -q "$service" 2>> "$LOG") && [ -n "$id" ] || return 1
    [ "$(docker inspect -f '{{.Config.Image}}' "$id")" = "$REGISTRY/shaya-$service:$1" ] || return 1
  done
}

responds() {
  local address path
  address=$(docker compose port web 80 2>> "$LOG") && [ -n "$address" ] || return 1
  for path in / $HEALTH_PATHS; do
    curl -fsS -m 10 -o /dev/null "http://$address$path" 2>> "$LOG" || return 1
  done
}

healthy() {
  local deadline=$((SECONDS + HEALTH_TIMEOUT))
  while [ "$SECONDS" -lt "$deadline" ]; do
    if running_tag_is "$1" && responds; then return 0; fi
    sleep 2
  done
  docker compose logs --no-color --tail 200 >> "$LOG" 2>&1 || true
  return 1
}

main() {
  local tag commit previous_commit previous_tag revision service id
  cd "$(dirname "$(readlink -f "$0")")/.."
  mkdir -p .deploy
  unset IMAGE_TAG
  # Si se corta la conexión, el despliegue termina igual
  trap '' HUP PIPE

  tag="${SSH_ORIGINAL_COMMAND-${1-}}"
  [[ "$tag" =~ ^sha-[0-9a-f]{7}$ ]] || fail "versión no válida; se espera sha-1a2b3c4"

  exec 9> .deploy/lock
  flock -n 9 || fail "ya hay un despliegue en curso"

  say "Desplegando $tag"
  git fetch -q origin main >> "$LOG" 2>&1 || fail "no se pudo consultar GitHub"
  commit=$(git rev-parse -q --verify "${tag#sha-}^{commit}") || fail "$tag no existe en main"
  git merge-base --is-ancestor "$commit" FETCH_HEAD || fail "$tag no pertenece a main"
  git cat-file -e "$commit:scripts/deploy.sh" 2>> "$LOG" || fail "$tag es anterior al despliegue automático"
  git merge-base --is-ancestor HEAD FETCH_HEAD || fail "el servidor tiene commits que no están en main"

  # Se descarga todo antes de tocar la aplicación
  for service in $SERVICES; do
    docker pull -q "$REGISTRY/shaya-$service:$tag" >> "$LOG" 2>&1 \
      || fail "no se pudo descargar shaya-$service:$tag"
  done
  say "Imágenes descargadas"

  previous_commit=$(git rev-parse HEAD)
  previous_tag=$(current_tag)
  if [ -z "$previous_tag" ]; then
    # Primer despliegue: se conservan como «local» las imágenes en uso
    for service in $SERVICES; do
      id=$(docker compose ps -q "$service" 2>> "$LOG") && [ -n "$id" ] \
        || fail "$service no está en marcha: no habría versión a la que volver"
      docker tag "$(docker inspect -f '{{.Image}}' "$id")" "$REGISTRY/shaya-$service:local"
    done
    previous_tag=local
  fi

  revision=$(db_revision) || fail "no se pudo consultar la base"
  backup "$tag" || fail "el respaldo falló; no se cambió nada"

  switch_code "$commit" || fail "$tag choca con archivos modificados en el servidor; no se cambió nada"
  if start "$tag" && healthy "$tag"; then
    clean_images "$tag" "$previous_tag"
    say "Listo: $tag en marcha"
    return 0
  fi

  say "$tag no responde bien"
  if [ "$(db_revision)" != "$revision" ]; then
    # Las imágenes anteriores no arrancan con una base más nueva que ellas
    fail "la base ya se migró: no se vuelve atrás de forma automática. Ver docs/despliegue.md"
  fi
  # La versión instalada a mano puede ser anterior a /api/v1/health
  [ "$previous_tag" != local ] || HEALTH_PATHS="/api/v1 /chat/health"
  if switch_code "$previous_commit" && start "$previous_tag" && healthy "$previous_tag"; then
    fail "se volvió a la versión anterior ($previous_tag)"
  fi
  fail "tampoco responde la versión anterior ($previous_tag): revisar el servidor"
}

# En una sola línea: el despliegue puede reemplazar este archivo mientras corre
main "$@"; exit
