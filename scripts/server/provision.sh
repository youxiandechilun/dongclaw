#!/usr/bin/env bash
set -Eeuo pipefail

STAGING=${1:?缺少暂存目录}
RELEASE_ID=${2:?缺少版本号}
DOMAIN=${3:?缺少域名}
APP_ROOT=/opt/dongclaw
RELEASE_ROOT="$APP_ROOT/releases"
RELEASE_DIR="$RELEASE_ROOT/$RELEASE_ID"
ENV_DIR=/etc/dongclaw
ENV_FILE="$ENV_DIR/dongclaw.env"

if ! command -v dnf >/dev/null 2>&1; then
    echo "当前部署脚本要求 CentOS Stream 9 / RHEL 9 的 dnf 环境" >&2
    exit 1
fi
PACKAGES=()
command -v nginx >/dev/null 2>&1 || PACKAGES+=(nginx)
command -v mysql >/dev/null 2>&1 || PACKAGES+=(mysql-server)
[[ -x /usr/lib/jvm/jre-21-openjdk/bin/java ]] || PACKAGES+=(java-21-openjdk-headless)
command -v certbot >/dev/null 2>&1 || PACKAGES+=(certbot python3-certbot-nginx)
command -v curl >/dev/null 2>&1 || PACKAGES+=(curl)
if (( ${#PACKAGES[@]} > 0 )); then
    dnf install -y "${PACKAGES[@]}"
fi

id -u dongclaw >/dev/null 2>&1 || useradd --system --home-dir "$APP_ROOT" --shell /usr/sbin/nologin dongclaw
install -d -m 0755 "$RELEASE_ROOT" "$ENV_DIR"
install -d -o dongclaw -g dongclaw -m 0750 /var/log/dongclaw

if [[ ! -f "$ENV_FILE" ]]; then
    install -m 0600 /tmp/dongclaw.env.upload "$ENV_FILE"
fi
rm -f /tmp/dongclaw.env.upload
set -a
source "$ENV_FILE"
set +a

systemctl enable --now mysqld
mysql --protocol=socket <<SQL
CREATE DATABASE IF NOT EXISTS dongclaw CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'dongclaw'@'127.0.0.1' IDENTIFIED BY '${SPRING_DATASOURCE_PASSWORD}';
ALTER USER 'dongclaw'@'127.0.0.1' IDENTIFIED BY '${SPRING_DATASOURCE_PASSWORD}';
GRANT ALL PRIVILEGES ON dongclaw.* TO 'dongclaw'@'127.0.0.1';
FLUSH PRIVILEGES;
SQL

TABLE_COUNT=$(mysql --protocol=socket --batch --skip-column-names --execute="SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='dongclaw'")
if [[ "$TABLE_COUNT" == "0" ]]; then
    for migration in "$STAGING"/migrations/*.sql; do
        mysql --protocol=socket --default-character-set=utf8mb4 dongclaw < "$migration"
    done
else
    LEGACY_LOCAL_ACTION_INDEX=$(mysql --protocol=socket --batch --skip-column-names --execute="
        SELECT COUNT(*)
        FROM information_schema.statistics
        WHERE table_schema = 'dongclaw'
          AND table_name = 'ai_local_action_batches'
          AND index_name = 'uk_ai_local_action_batches_task'
    ")
    if [[ "$LEGACY_LOCAL_ACTION_INDEX" != "0" ]]; then
        install -d -m 0700 "$APP_ROOT/backups"
        MIGRATION_BACKUP="$APP_ROOT/backups/dongclaw-before-055-$RELEASE_ID.sql"
        mysqldump --protocol=socket --single-transaction --routines --events --triggers \
            --hex-blob --set-gtid-purged=OFF --databases dongclaw > "$MIGRATION_BACKUP"
        chmod 0600 "$MIGRATION_BACKUP"
        mysql --protocol=socket --default-character-set=utf8mb4 dongclaw \
            < "$STAGING/migrations/055_read_only_local_paths.sql"
    fi
fi

if [[ -e "$RELEASE_DIR" ]]; then
    echo "版本目录已存在：$RELEASE_DIR" >&2
    exit 1
fi
mv "$STAGING" "$RELEASE_DIR"
chown -R root:root "$RELEASE_DIR"
find "$RELEASE_DIR" -type d -exec chmod 0755 {} +
find "$RELEASE_DIR" -type f -exec chmod 0644 {} +
ln -sfn "$RELEASE_DIR" "$APP_ROOT/current.next"
mv -Tf "$APP_ROOT/current.next" "$APP_ROOT/current"

install -m 0644 "$RELEASE_DIR/dongclaw.service" /etc/systemd/system/dongclaw.service
sed "s/__DOMAIN__/$DOMAIN/g" "$RELEASE_DIR/nginx.conf" > /etc/nginx/conf.d/dongclaw.conf
if command -v getenforce >/dev/null 2>&1 && [[ "$(getenforce)" == "Enforcing" ]]; then
    setsebool -P httpd_can_network_connect 1
    chcon -R -t httpd_sys_content_t "$RELEASE_DIR/admin"
fi
nginx -t
systemctl daemon-reload

if [[ -f /tmp/dongclaw-admin.env.upload ]]; then
    set -a
    source /tmp/dongclaw-admin.env.upload
    set +a
    ADMIN_COUNT=$(mysql --protocol=socket --batch --skip-column-names dongclaw --execute="SELECT COUNT(*) FROM administrators")
    ADMIN_COMMAND=
    if [[ "$ADMIN_COUNT" == "0" ]]; then
        ADMIN_COMMAND=create-admin
    elif [[ "${DONGCLAW_ADMIN_RESET:-false}" == "true" ]]; then
        ADMIN_COMMAND=reset-admin-password
    fi
    if [[ -n "$ADMIN_COMMAND" ]]; then
        runuser -u dongclaw -p -- /usr/lib/jvm/jre-21-openjdk/bin/java -jar "$RELEASE_DIR/backend.jar" \
            --spring.main.web-application-type=none --dongclaw.command="$ADMIN_COMMAND"
    fi
    rm -f /tmp/dongclaw-admin.env.upload
fi

systemctl enable --now dongclaw nginx
systemctl restart dongclaw nginx
for attempt in {1..30}; do
    curl -fsS http://127.0.0.1:18081/actuator/health && break
    if [[ "$attempt" == "30" ]]; then
        journalctl -u dongclaw -n 120 --no-pager
        exit 1
    fi
    sleep 2
done

if [[ ! -f "/etc/letsencrypt/live/$DOMAIN/fullchain.pem" ]]; then
    certbot --nginx -d "$DOMAIN" --non-interactive --agree-tos --register-unsafely-without-email --redirect
else
    certbot install --cert-name "$DOMAIN" --nginx --non-interactive || true
fi
nginx -t
systemctl reload nginx
curl -fsS "https://$DOMAIN/actuator/health"
