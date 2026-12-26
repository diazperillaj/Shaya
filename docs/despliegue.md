# Despliegue a producción

Cada fusión en `main` publica sus imágenes en GHCR y deja un despliegue **en
espera de aprobación**. Al aprobarlo, el servidor se actualiza solo.

```text
fusión en main → CI → imágenes en GHCR → apruebas → GitHub entra por Tailscale
  → el servidor respalda la base, cambia de versión y comprueba que responde
```

El servidor no abre puertos para esto: GitHub llega por una red privada de
[Tailscale](https://tailscale.com) con el usuario `deploy`, que no tiene acceso a
Docker ni a los archivos: solo puede pedir que se ejecute
[`scripts/deploy.sh`](../scripts/deploy.sh).

## Uso

- **Desplegar:** en *Actions → Desplegar*, abrir la ejecución en espera y pulsar
  *Review deployments → production → Approve and deploy*. La web se interrumpe
  unos segundos mientras cambian los contenedores.
- **Volver a una versión anterior o repetir:** *Actions → Desplegar → Run
  workflow*, con la versión (`sha-1a2b3c4`). Vacío usa la última de `main`.
- **Desde el servidor:** `bash scripts/deploy.sh sha-1a2b3c4`.

## Qué hace el script

1. Comprueba que la versión pertenezca a `main` y descarga sus imágenes.
2. Respalda la base en `backups/auto_*.dump` y verifica el archivo. Conserva los
   10 más recientes; los respaldos manuales no se tocan.
3. Cambia el código y las imágenes, y espera a que respondan la web,
   `/api/v1/health` y `/chat/health`.
4. Si no responden en 2 minutos, vuelve a la versión anterior.

El detalle queda en el servidor, en `.deploy/deploy.log`; en GitHub, que es
público, solo se ve el resumen.

## Si algo falla

| Mensaje | Qué hacer |
|---|---|
| `se volvió a la versión anterior` | El sistema sigue en marcha. Revisar `.deploy/deploy.log`. |
| `choca con archivos modificados en el servidor` | No se cambió nada. Ver cuáles son con `git status`. |
| `la base ya se migró` | La versión nueva modificó la base y luego falló. Ver abajo. |
| `Hay una versión más nueva` | Se aprobó una ejecución antigua. Aprobar la más reciente. |

### La base ya se migró

El código anterior puede no funcionar con la base nueva, así que el script se
detiene. Lo preferible es corregir el error y desplegar otra versión. Si no se
puede esperar, se restaura el respaldo de ese despliegue. **Se pierde lo
registrado después del respaldo.** En `/opt/shaya`:

```bash
docker compose stop backend chatbot
docker compose exec -T db sh -c 'pg_restore -U "$POSTGRES_USER" -d postgres \
  --clean --if-exists --create' < backups/auto_FECHA_sha-FALLIDA.dump
bash scripts/deploy.sh sha-ANTERIOR
```

## Configuración inicial

Se hace una sola vez y **antes** de fusionar el workflow en `main`: si el entorno
`production` no existe, GitHub lo crea sin aprobación.

### 1. Tailscale

En *Access controls*, la política de la red. Los equipos propios llegan a todo;
GitHub, solo al SSH del servidor:

```json
{
  "tagOwners": {
    "tag:server": ["autogroup:admin"],
    "tag:ci": ["autogroup:admin"]
  },
  "grants": [
    { "src": ["autogroup:member"], "dst": ["*"], "ip": ["*"] },
    { "src": ["tag:ci"], "dst": ["tag:server"], "ip": ["tcp:22"] }
  ]
}
```

En el servidor, [instalar Tailscale](https://tailscale.com/download/linux) y
unirlo a la red sin cambiar su DNS:

```bash
sudo tailscale up --advertise-tags=tag:server --accept-dns=false
tailscale ip -4
```

En *Settings → Trust credentials*, crear una credencial **OpenID Connect**. No
hay clave que guardar: solo sirve para este repositorio y este entorno.

| Campo | Valor |
|---|---|
| Issuer | GitHub |
| Subject | `repo:diazperillaj/Shaya:environment:production` |
| Scopes | *Auth Keys*, escritura, con `tag:ci` |

### 2. GitHub

En *Settings → Environments*, crear `production`:

- *Required reviewers*: el responsable, sin *Prevent self-review*.
- *Allow administrators to bypass*: desactivado.
- *Deployment branches*: solo `main`.

Y sus secretos (*Environment secrets*):

| Secreto | Contenido |
|---|---|
| `TS_CLIENT_ID`, `TS_AUDIENCE` | Los de la credencial de Tailscale |
| `DEPLOY_USER` | `deploy` |
| `DEPLOY_HOST` | IP de Tailscale del servidor (`100.x.y.z`) |
| `DEPLOY_KNOWN_HOSTS` | Salida, en el servidor, de `echo "$(tailscale ip -4) $(cat /etc/ssh/ssh_host_ed25519_key.pub)"` |
| `DEPLOY_SSH_KEY` | La llave privada; ver el paso siguiente |

### 3. Llave y usuario de despliegue

La llave se crea en el equipo del administrador y va directo a GitHub. No se
muestra ni se guarda en ningún otro sitio; al servidor solo llega la pública:

```bash
ssh-keygen -q -t ed25519 -N '' -C github-deploy -f github-deploy
gh secret set DEPLOY_SSH_KEY --env production --repo diazperillaj/Shaya < github-deploy
cat github-deploy.pub && rm github-deploy github-deploy.pub
```

En el servidor, con el usuario dueño de `/opt/shaya` (aquí, `jdiazp`), pegar la
llave pública:

```bash
read -r PUB
```

Y crear el usuario. No debe entrar al grupo `docker`, que equivale a ser
administrador del servidor:

```bash
sudo useradd --create-home --shell /bin/bash deploy
sudo usermod --password '*' deploy
sudo install -d -o deploy -g deploy -m 700 /home/deploy/.ssh
printf 'command="sudo -n -u jdiazp /usr/bin/bash /opt/shaya/scripts/deploy.sh \\"$SSH_ORIGINAL_COMMAND\\"",restrict %s\n' "$PUB" | sudo tee /home/deploy/.ssh/authorized_keys > /dev/null
sudo chown deploy:deploy /home/deploy/.ssh/authorized_keys
sudo chmod 600 /home/deploy/.ssh/authorized_keys
h='[0-9a-f]'
echo "deploy ALL=(jdiazp) NOPASSWD: /usr/bin/bash /opt/shaya/scripts/deploy.sh sha-$h$h$h$h$h$h$h" | sudo tee /etc/sudoers.d/shaya-deploy > /dev/null
sudo chmod 440 /etc/sudoers.d/shaya-deploy
sudo visudo -c -f /etc/sudoers.d/shaya-deploy
find /opt/shaya -maxdepth 1 -name '.env*' ! -name '*.example' -exec chmod 600 {} +
chmod 700 /opt/shaya/backups
```

Para cambiar la llave se repite este paso, sin las dos primeras líneas. Para
quitar el acceso: `sudo userdel --remove deploy`.

### 4. Primera vez

Tras fusionar en `main`, llevar el script al servidor, sin reiniciar nada:

```bash
cd /opt/shaya && git pull --ff-only
```

Luego, aprobar el despliegue en GitHub.
